package com.iris.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.iris.agent.domain.dto.ChatHistoryMessage;
import com.iris.agent.domain.dto.ChatSessionItem;
import com.iris.agent.domain.dto.IrisChatFile;
import com.iris.agent.domain.dto.IrisChatMessage;
import com.iris.agent.domain.entity.AgentChatSession;
import com.iris.agent.mapper.AgentChatSessionMapper;
import com.iris.agent.memory.AgentChatLimits;
import com.iris.agent.memory.IrisChatMessageCodec;
import com.iris.agent.memory.RedisChatMemoryStore;
import com.iris.agent.service.ai.SessionTitleAiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Session index in MySQL (user-isolated, max {@link AgentChatLimits#MAX_SESSIONS}),
 * message bodies in Redis (max {@link AgentChatLimits#MAX_MESSAGES} per session).
 * preview = session title (AI-generated after first user/assistant round).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentChatSessionService {

    private final AgentChatSessionMapper agentChatSessionMapper;
    private final RedisChatMemoryStore redisChatMemoryStore;
    private final SessionTitleAiService sessionTitleAiService;

    @Transactional
    public void touchSession(Long userId, String sessionId, String userMessage) {
        if (userId == null || !StringUtils.hasText(sessionId)) {
            return;
        }
        String sid = sessionId.trim();
        LocalDateTime now = LocalDateTime.now();
        AgentChatSession existing = findByUserAndSession(userId, sid);
        if (existing == null) {
            AgentChatSession row = new AgentChatSession();
            row.setUserId(userId);
            row.setSessionId(sid);
            row.setPreview("新会话");
            row.setTitleReady(0);
            row.setLastActiveAt(now);
            row.setIsDeleted(0);
            row.setCreateTime(now);
            row.setUpdateTime(now);
            agentChatSessionMapper.insert(row);
            trimOldestByCreateTime(userId);
            return;
        }
        existing.setLastActiveAt(now);
        existing.setUpdateTime(now);
        agentChatSessionMapper.updateById(existing);
    }

    /**
     * After first round (complete or stopped), generate session title from user + assistant text.
     * Returns the title (existing or newly generated).
     */
    public String ensureAiTitle(Long userId, String sessionId, String userMessage, String assistantReply) {
        if (userId == null || !StringUtils.hasText(sessionId)) {
            return "新会话";
        }
        AgentChatSession row = findByUserAndSession(userId, sessionId.trim());
        if (row == null) {
            return "新会话";
        }
        if (row.getTitleReady() != null && row.getTitleReady() == 1 && StringUtils.hasText(row.getPreview())) {
            return row.getPreview();
        }
        String title = generateTitle(userMessage, assistantReply);
        row.setPreview(title);
        row.setTitleReady(1);
        row.setUpdateTime(LocalDateTime.now());
        agentChatSessionMapper.updateById(row);
        return title;
    }

    @Transactional
    public void removeSession(Long userId, String sessionId) {
        if (userId == null || !StringUtils.hasText(sessionId)) {
            return;
        }
        String sid = sessionId.trim();
        AgentChatSession existing = findByUserAndSession(userId, sid);
        if (existing != null) {
            agentChatSessionMapper.deleteById(existing.getId());
        }
        redisChatMemoryStore.deleteMessages(userId, sid);
    }

    public List<ChatSessionItem> listSessions(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        LocalDateTime expireBefore = LocalDateTime.now().minus(AgentChatLimits.TTL);
        purgeExpired(userId, expireBefore);
        List<AgentChatSession> rows = agentChatSessionMapper.selectList(
                new LambdaQueryWrapper<AgentChatSession>()
                        .eq(AgentChatSession::getUserId, userId)
                        .eq(AgentChatSession::getIsDeleted, 0)
                        .ge(AgentChatSession::getLastActiveAt, expireBefore)
                        .orderByDesc(AgentChatSession::getLastActiveAt)
                        .last("LIMIT " + AgentChatLimits.MAX_SESSIONS)
        );
        List<ChatSessionItem> items = new ArrayList<>(rows.size());
        for (AgentChatSession row : rows) {
            items.add(new ChatSessionItem(
                    row.getSessionId(),
                    toEpochMillis(row.getLastActiveAt()),
                    StringUtils.hasText(row.getPreview()) ? row.getPreview() : "新会话"
            ));
        }
        return items;
    }

    private void purgeExpired(Long userId, LocalDateTime expireBefore) {
        List<AgentChatSession> expired = agentChatSessionMapper.selectList(
                new LambdaQueryWrapper<AgentChatSession>()
                        .eq(AgentChatSession::getUserId, userId)
                        .eq(AgentChatSession::getIsDeleted, 0)
                        .lt(AgentChatSession::getLastActiveAt, expireBefore)
                        .last("LIMIT 50")
        );
        for (AgentChatSession row : expired) {
            agentChatSessionMapper.deleteById(row.getId());
            redisChatMemoryStore.deleteMessages(userId, row.getSessionId());
        }
    }

    public List<ChatHistoryMessage> listMessages(Long userId, String sessionId) {
        if (userId == null || !StringUtils.hasText(sessionId)) {
            return Collections.emptyList();
        }
        String sid = sessionId.trim();
        AgentChatSession owned = findByUserAndSession(userId, sid);
        if (owned == null) {
            return Collections.emptyList();
        }
        List<IrisChatMessage> messages = redisChatMemoryStore.getIrisMessages(userId, sid);
        List<ChatHistoryMessage> result = new ArrayList<>();
        for (IrisChatMessage message : messages) {
            if (message == null || !StringUtils.hasText(message.getRole())) {
                continue;
            }
            String role = message.getRole().toLowerCase();
            if (!"user".equals(role) && !"assistant".equals(role)) {
                continue;
            }
            // Hide tool-call intermediate AiMessages (empty UI by design).
            if ("assistant".equals(role)
                    && message.getToolRequests() != null
                    && !message.getToolRequests().isEmpty()) {
                continue;
            }
            String uiText = message.getUiText();
            String modelText = message.getModelText() == null ? "" : message.getModelText();
            // Empty string uiText must still fall back to modelText ("" is not null).
            if (!StringUtils.hasText(uiText)) {
                if (!message.allAttachments().isEmpty()
                        || IrisChatMessageCodec.looksLikeInternalFilePrompt(modelText)
                        || ("user".equals(role) && IrisChatMessageCodec.looksLikeExtractDump(modelText))) {
                    uiText = "";
                } else {
                    uiText = modelText;
                }
            }
            // Never drop assistant replies just because they look long; only strip OCR dumps.
            if ("assistant".equals(role) && IrisChatMessageCodec.looksLikeExtractDump(uiText)) {
                // Prefer non-dump modelText if uiText was wrongly filled with extract dump.
                if (StringUtils.hasText(modelText) && !IrisChatMessageCodec.looksLikeExtractDump(modelText)) {
                    uiText = modelText;
                } else {
                    continue;
                }
            }
            if ("user".equals(role) && IrisChatMessageCodec.looksLikeExtractDump(uiText)) {
                uiText = "";
            }
            uiText = com.iris.agent.util.AssistantTextSanitizer.sanitizeVisible(uiText);
            java.util.List<IrisChatFile> files = new java.util.ArrayList<>(message.allAttachments());
            // File-only user turns: uiText is empty; recover attachment from modelText if missing.
            if ("user".equals(role) && files.isEmpty()) {
                java.util.List<IrisChatFile> parsed =
                        IrisChatMessageCodec.tryParseFilesFromContent(message.getModelText());
                if (!parsed.isEmpty()) {
                    files.addAll(parsed);
                }
            }
            IrisChatFile file = files.isEmpty() ? null : files.get(0);
            if (!StringUtils.hasText(uiText) && file == null) {
                continue;
            }
            result.add(new ChatHistoryMessage(role, uiText == null ? "" : uiText, files.isEmpty() ? null : files));
        }
        return result;
    }

    private String generateTitle(String userMessage, String assistantReply) {
        String dialogue = "用户：" + safe(userMessage) + "\n助手：" + safe(assistantReply);
        try {
            String title = sessionTitleAiService.summarize(dialogue);
            if (StringUtils.hasText(title)) {
                String cleaned = title.replace("\n", " ").replace("\"", "").trim();
                if (cleaned.length() > 16) {
                    cleaned = cleaned.substring(0, 16);
                }
                if (StringUtils.hasText(cleaned)) {
                    return cleaned;
                }
            }
        } catch (Exception e) {
            log.warn("generate session title failed: {}", e.getMessage());
        }
        return fallbackTitle(userMessage);
    }

    private static String fallbackTitle(String userMessage) {
        if (!StringUtils.hasText(userMessage)) {
            return "新会话";
        }
        String oneLine = userMessage.replace("\n", " ").trim();
        if (oneLine.length() <= 16) {
            return oneLine;
        }
        return oneLine.substring(0, 16) + "...";
    }

    private static String safe(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String one = text.replace("\n", " ").trim();
        return one.length() > 200 ? one.substring(0, 200) : one;
    }

    private void trimOldestByCreateTime(Long userId) {
        Long count = agentChatSessionMapper.selectCount(
                new LambdaQueryWrapper<AgentChatSession>()
                        .eq(AgentChatSession::getUserId, userId)
                        .eq(AgentChatSession::getIsDeleted, 0)
        );
        if (count == null || count <= AgentChatLimits.MAX_SESSIONS) {
            return;
        }
        long overflow = count - AgentChatLimits.MAX_SESSIONS;
        List<AgentChatSession> oldest = agentChatSessionMapper.selectList(
                new LambdaQueryWrapper<AgentChatSession>()
                        .eq(AgentChatSession::getUserId, userId)
                        .eq(AgentChatSession::getIsDeleted, 0)
                        .orderByAsc(AgentChatSession::getCreateTime)
                        .last("LIMIT " + overflow)
        );
        for (AgentChatSession row : oldest) {
            agentChatSessionMapper.deleteById(row.getId());
            redisChatMemoryStore.deleteMessages(userId, row.getSessionId());
        }
    }

    private AgentChatSession findByUserAndSession(Long userId, String sessionId) {
        return agentChatSessionMapper.selectOne(
                new LambdaQueryWrapper<AgentChatSession>()
                        .eq(AgentChatSession::getUserId, userId)
                        .eq(AgentChatSession::getSessionId, sessionId)
                        .eq(AgentChatSession::getIsDeleted, 0)
                        .last("LIMIT 1")
        );
    }

    private static long toEpochMillis(LocalDateTime time) {
        if (time == null) {
            return 0L;
        }
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
