package com.iris.agent.controller.outer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iris.agent.domain.dto.ChatHistoryMessage;
import com.iris.agent.domain.dto.ChatReply;
import com.iris.agent.domain.dto.ChatRequest;
import com.iris.agent.domain.dto.ChatSessionItem;
import com.iris.agent.domain.dto.IrisChatFile;
import com.iris.agent.domain.enums.AgentIntent;
import com.iris.agent.memory.AgentChatAttachmentHolder;
import com.iris.agent.memory.RedisChatMemoryStore;
import com.iris.agent.service.AgentChatSessionService;
import com.iris.agent.service.AgentRouterService;
import com.iris.agent.tools.DocumentRecognizeGuard;
import com.iris.agent.util.AssistantTextSanitizer;
import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.Result;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.security.context.DelegatedUserHolder;
import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;
import dev.langchain4j.service.TokenStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
public class ChatController {
    private final AgentRouterService agentRouterService;
    private final AgentChatSessionService agentChatSessionService;
    private final ObjectMapper objectMapper;
    private final FileFeignClient fileFeignClient;
    private final DocumentRecognizeGuard documentRecognizeGuard;
    private final ExecutorService executorService;

    @PostMapping("/chat")
    public Result<ChatReply> chat(@RequestBody ChatRequest request) {
        LoginUser user = requireLogin();
        if (request == null) {
            throw new BizException("消息不能为空");
        }
        String sessionId = resolveSessionId(request.getSessionId());
        String memoryId = RedisChatMemoryStore.memoryId(user.getUserId(), sessionId);
        bindAttachments(memoryId, request, request.getDisplayContent());
        String message = resolveUserMessage(memoryId, request);
        String uiSeed = resolveUiSeed(request, message);
        documentRecognizeGuard.beginTurn(memoryId);
        try {
            agentChatSessionService.touchSession(user.getUserId(), sessionId, uiSeed);
            String reply = agentRouterService.chat(memoryId, message);
            String title = agentChatSessionService.ensureAiTitle(user.getUserId(), sessionId, uiSeed, reply);
            return Result.success(new ChatReply(sessionId, reply, title));
        } finally {
            documentRecognizeGuard.endTurn(memoryId);
            AgentChatAttachmentHolder.clear(memoryId);
        }
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody ChatRequest request) {
        LoginUser user = requireLogin();
        if (request == null) {
            throw new BizException("消息不能为空");
        }
        String sessionId = resolveSessionId(request.getSessionId());
        String memoryId = RedisChatMemoryStore.memoryId(user.getUserId(), sessionId);
        bindAttachments(memoryId, request, request.getDisplayContent());
        String message = resolveUserMessage(memoryId, request);
        String uiSeed = resolveUiSeed(request, message);
        log.info("chatStream userId={} sessionId={} messageLen={} hasFile={}",
                user.getUserId(), sessionId, message.length(),
                hasRequestFiles(request));
        agentChatSessionService.touchSession(user.getUserId(), sessionId, uiSeed);
        documentRecognizeGuard.beginTurn(memoryId);

        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);
        AtomicBoolean clientGone = new AtomicBoolean(false);
        AtomicBoolean finished = new AtomicBoolean(false);
        AssistantTextSanitizer.StreamFilter streamFilter = new AssistantTextSanitizer.StreamFilter();

        Runnable markGone = () -> clientGone.set(true);
        emitter.onCompletion(markGone);
        emitter.onTimeout(markGone);
        emitter.onError(e -> markGone.run());

        try {
            sendEvent(emitter, Map.of("type", "meta", "sessionId", sessionId));
        } catch (IOException e) {
            emitter.completeWithError(e);
            return emitter;
        }

        // SSE returns immediately; request-thread SecurityContext is cleared in filter finally.
        // Always continue on a worker with the captured LoginUser so Feign can forward X-User-*.
        Long userId = user.getUserId();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        LoginUser loginUser = user;
        // DOCUMENT intent (incl. short confirms like「可以」「创建并提交」) must use blocking chat
        // on a worker that keeps LoginUser, otherwise Feign drops X-User-* and document returns 未登录.
        AgentIntent intent = agentRouterService.classify(memoryId, message);
        boolean toolHeavy = intent == AgentIntent.DOCUMENT
                || intent == AgentIntent.TICKET
                || hasRequestFiles(request)
                || message.contains("fileId=")
                || message.contains("[session-file]")
                || AgentRouterService.looksLikeDocumentOp(message)
                || AgentRouterService.looksLikeTicketOp(message);

        CompletableFuture.runAsync(() -> {
            try {
                bindWorkerUser(authentication, loginUser);
                if (toolHeavy) {
                    // DashScope streaming + tools often loops; blocking chat is more reliable.
                    runToolHeavyStream(
                            emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed, message);
                    return;
                }
                TokenStream tokenStream = agentRouterService.chatStream(memoryId, message);
                tokenStream
                        .onPartialResponse(token -> {
                            if (clientGone.get() || token == null) {
                                return;
                            }
                            // Tool callbacks may hop threads — re-bind user for Feign.
                            bindWorkerUser(authentication, loginUser);
                            String safeDelta = streamFilter.push(token);
                            if (!StringUtils.hasText(safeDelta)) {
                                return;
                            }
                            try {
                                sendEvent(emitter, Map.of("type", "delta", "content", safeDelta));
                            } catch (IOException ex) {
                                clientGone.set(true);
                            }
                        })
                        .onCompleteResponse(response -> {
                            try {
                                bindWorkerUser(authentication, loginUser);
                                streamFilter.finish();
                                finishStream(
                                        emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed,
                                        streamFilter.fullClean());
                            } finally {
                                clearWorkerUser();
                            }
                        })
                        .onError(error -> {
                            try {
                                bindWorkerUser(authentication, loginUser);
                                log.warn("chat stream error: {}", error.getMessage());
                                try {
                                    if (!clientGone.get()) {
                                        sendEvent(emitter, Map.of(
                                                "type", "error",
                                                "message", error.getMessage() == null ? "stream failed" : error.getMessage()
                                        ));
                                    }
                                } catch (Exception ignored) {
                                    // ignore
                                }
                                streamFilter.finish();
                                finishStream(emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed,
                                        streamFilter.fullClean());
                            } finally {
                                clearWorkerUser();
                            }
                        })
                        .start();
            } catch (Exception e) {
                log.warn("chat worker failed: {}", e.getMessage(), e);
                finishStream(emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed, "");
                clearWorkerUser();
            } finally {
                if (toolHeavy) {
                    clearWorkerUser();
                }
            }
        }, executorService);

        return emitter;
    }

    private static void bindWorkerUser(Authentication authentication, LoginUser loginUser) {
        if (authentication != null) {
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        SecurityContextHolderUtil.setCurrentUser(loginUser);
        DelegatedUserHolder.set(loginUser);
    }

    private static void clearWorkerUser() {
        SecurityContextHolder.clearContext();
        SecurityContextHolderUtil.clear();
        DelegatedUserHolder.clear();
    }

    private void runToolHeavyStream(SseEmitter emitter,
                                    AtomicBoolean finished,
                                    AtomicBoolean clientGone,
                                    Long userId,
                                    String sessionId,
                                    String memoryId,
                                    String uiSeed,
                                    String message) {
        try {
            String reply = agentRouterService.chat(memoryId, message);
            String clean = AssistantTextSanitizer.sanitizeVisible(reply);
            if (!clientGone.get() && StringUtils.hasText(clean)) {
                // Chunk so the UI reveal animation still feels like streaming.
                int i = 0;
                while (i < clean.length() && !clientGone.get()) {
                    int end = Math.min(i + 24, clean.length());
                    String chunk = clean.substring(i, end);
                    try {
                        sendEvent(emitter, Map.of("type", "delta", "content", chunk));
                    } catch (IOException ex) {
                        clientGone.set(true);
                        break;
                    }
                    i = end;
                }
            }
            finishStream(emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed, clean);
        } catch (Exception e) {
            log.warn("tool-heavy chat failed: {}", e.getMessage(), e);
            try {
                if (!clientGone.get()) {
                    sendEvent(emitter, Map.of(
                            "type", "error",
                            "message", e.getMessage() == null ? "chat failed" : e.getMessage()
                    ));
                }
            } catch (Exception ignored) {
                // ignore
            }
            finishStream(emitter, finished, clientGone, userId, sessionId, memoryId, uiSeed, "");
        }
    }

    private void finishStream(SseEmitter emitter,
                              AtomicBoolean finished,
                              AtomicBoolean clientGone,
                              Long userId,
                              String sessionId,
                              String memoryId,
                              String uiSeed,
                              String assistantReply) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        documentRecognizeGuard.endTurn(memoryId);
        AgentChatAttachmentHolder.clear(memoryId);
        String title = "新会话";
        try {
            title = agentChatSessionService.ensureAiTitle(userId, sessionId, uiSeed, assistantReply);
        } catch (Exception e) {
            log.warn("ensureAiTitle failed: {}", e.getMessage());
        }
        if (!clientGone.get()) {
            try {
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("type", "done");
                done.put("sessionId", sessionId);
                done.put("title", title);
                sendEvent(emitter, done);
            } catch (Exception ignored) {
                // ignore
            }
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // ignore
            }
        }
    }

    private void sendEvent(SseEmitter emitter, Map<String, ?> payload) throws IOException {
        emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(payload), MediaType.APPLICATION_JSON));
    }

    @GetMapping("/chat/sessions")
    public Result<List<ChatSessionItem>> sessions() {
        LoginUser user = requireLogin();
        return Result.success(agentChatSessionService.listSessions(user.getUserId()));
    }

    @GetMapping("/chat/sessions/{sessionId}/messages")
    public Result<List<ChatHistoryMessage>> messages(@PathVariable("sessionId") String sessionId) {
        LoginUser user = requireLogin();
        if (!StringUtils.hasText(sessionId)) {
            throw new BizException("sessionId 不能为空");
        }
        return Result.success(agentChatSessionService.listMessages(user.getUserId(), sessionId));
    }

    @PostMapping("/chat/clear")
    public Result<String> clear(@RequestBody ChatRequest request) {
        LoginUser user = requireLogin();
        String sessionId = resolveSessionId(request == null ? null : request.getSessionId());
        agentChatSessionService.removeSession(user.getUserId(), sessionId);
        return Result.success(sessionId);
    }

    private void bindAttachments(String memoryId, ChatRequest request, String displayContent) {
        AgentChatAttachmentHolder.clear(memoryId);
        java.util.List<IrisChatFile> files = resolveRequestFiles(request);
        if (!files.isEmpty()) {
            AgentChatAttachmentHolder.set(memoryId, files, displayContent == null ? "" : displayContent);
        }
    }

    private static final int MAX_CHAT_ATTACHMENTS = 10;

    private java.util.List<IrisChatFile> resolveRequestFiles(ChatRequest request) {
        java.util.LinkedHashMap<Long, IrisChatFile> byId = new java.util.LinkedHashMap<>();
        if (request != null && request.getFiles() != null) {
            for (IrisChatFile file : request.getFiles()) {
                IrisChatFile enriched = enrichFileMeta(file);
                if (enriched != null && enriched.getFileId() != null) {
                    byId.putIfAbsent(enriched.getFileId(), enriched);
                }
            }
        }
        if (byId.isEmpty() && request != null && request.getFile() != null) {
            IrisChatFile enriched = enrichFileMeta(request.getFile());
            if (enriched != null && enriched.getFileId() != null) {
                byId.put(enriched.getFileId(), enriched);
            }
        }
        java.util.List<IrisChatFile> out = new java.util.ArrayList<>(byId.values());
        if (out.size() > MAX_CHAT_ATTACHMENTS) {
            return out.subList(0, MAX_CHAT_ATTACHMENTS);
        }
        return out;
    }

    private static boolean hasRequestFiles(ChatRequest request) {
        if (request == null) {
            return false;
        }
        if (request.getFiles() != null) {
            for (IrisChatFile f : request.getFiles()) {
                if (f != null && f.getFileId() != null) {
                    return true;
                }
            }
        }
        return request.getFile() != null && request.getFile().getFileId() != null;
    }

    /**
     * Persist durable file metadata: refresh accessUrl from file service (drop blob: URLs).
     */
    private IrisChatFile enrichFileMeta(IrisChatFile file) {
        if (file == null || file.getFileId() == null) {
            return file;
        }
        String accessUrl = file.getAccessUrl();
        if (!StringUtils.hasText(accessUrl) || accessUrl.startsWith("blob:")) {
            try {
                String remote = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(file.getFileId()));
                if (StringUtils.hasText(remote)) {
                    accessUrl = remote;
                }
            } catch (Exception e) {
                log.warn("enrich file accessUrl failed, fileId={}: {}", file.getFileId(), e.getMessage());
            }
        }
        return IrisChatFile.builder()
                .fileId(file.getFileId())
                .originalName(file.getOriginalName())
                .contentType(file.getContentType())
                .fileSize(file.getFileSize())
                .accessUrl(accessUrl)
                .build();
    }

    private static String resolveUiSeed(ChatRequest request, String modelMessage) {
        if (request != null && request.getDisplayContent() != null) {
            String ui = request.getDisplayContent().trim();
            if (StringUtils.hasText(ui)) {
                return ui;
            }
        }
        java.util.List<IrisChatFile> files = request == null ? java.util.List.of() : resolveRequestFilesStatic(request);
        if (!files.isEmpty() && StringUtils.hasText(files.get(0).getOriginalName())) {
            if (files.size() == 1) {
                return files.get(0).getOriginalName();
            }
            return files.get(0).getOriginalName() + " 等" + files.size() + "个文件";
        }
        if (StringUtils.hasText(request != null ? request.getMessage() : null)) {
            return request.getMessage().trim();
        }
        return modelMessage;
    }

    /** Static helper for resolveUiSeed without needing instance enrich (already enriched in bind). */
    private static java.util.List<IrisChatFile> resolveRequestFilesStatic(ChatRequest request) {
        java.util.LinkedHashMap<Long, IrisChatFile> byId = new java.util.LinkedHashMap<>();
        if (request.getFiles() != null) {
            for (IrisChatFile file : request.getFiles()) {
                if (file != null && file.getFileId() != null) {
                    byId.putIfAbsent(file.getFileId(), file);
                }
            }
        }
        if (byId.isEmpty() && request.getFile() != null && request.getFile().getFileId() != null) {
            byId.put(request.getFile().getFileId(), request.getFile());
        }
        return new java.util.ArrayList<>(byId.values());
    }

    private static String resolveUserMessage(String memoryId, ChatRequest request) {
        AgentChatAttachmentHolder.Pending pending =
                memoryId == null ? null : AgentChatAttachmentHolder.get(memoryId);
        java.util.List<IrisChatFile> attached = pending == null ? java.util.List.of() : pending.getFiles();

        if (StringUtils.hasText(request.getMessage())) {
            // Text + file: still inject fileId/name so the model sees the attachment this turn.
            return com.iris.agent.memory.IrisChatMessageCodec.ensureFileMetaInContent(
                    request.getMessage().trim(), attached);
        }
        if (!attached.isEmpty()) {
            return com.iris.agent.memory.IrisChatMessageCodec.synthesizeFilePrompt(attached);
        }
        java.util.List<IrisChatFile> fromRequest = resolveRequestFilesStatic(request);
        if (!fromRequest.isEmpty()) {
            return com.iris.agent.memory.IrisChatMessageCodec.synthesizeFilePrompt(fromRequest);
        }
        throw new BizException("消息不能为空");
    }

    private static LoginUser requireLogin() {
        LoginUser user = RbacUserContext.currentUser();
        if (user == null || user.getUserId() == null) {
            throw new BizException("未登录，无法使用文档助手");
        }
        return user;
    }

    private static String resolveSessionId(String sessionId) {
        if (StringUtils.hasText(sessionId)) {
            return sessionId.trim();
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
