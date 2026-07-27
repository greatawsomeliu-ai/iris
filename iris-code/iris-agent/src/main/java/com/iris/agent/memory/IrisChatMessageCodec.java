package com.iris.agent.memory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iris.agent.domain.dto.IrisChatFile;
import com.iris.agent.domain.dto.IrisChatMessage;
import com.iris.agent.memory.AgentChatAttachmentHolder.Pending;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Serialize / deserialize IRIS chat turns; project to/from LangChain messages.
 * UI fields (uiText + attachment) are preserved independently of modelText.
 */
@Component
public class IrisChatMessageCodec {

    private static final TypeReference<List<IrisChatMessage>> IRIS_LIST =
            new TypeReference<List<IrisChatMessage>>() {};

    private final ObjectMapper objectMapper;

    public IrisChatMessageCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String toJson(List<IrisChatMessage> messages) {
        try {
            return objectMapper.writeValueAsString(messages == null ? List.of() : messages);
        } catch (Exception e) {
            throw new IllegalStateException("serialize iris chat messages failed", e);
        }
    }

    public List<IrisChatMessage> fromJson(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isArray() || root.isEmpty()) {
                return new ArrayList<>();
            }
            JsonNode first = root.get(0);
            if (first != null && first.hasNonNull("role")) {
                List<IrisChatMessage> list = objectMapper.readValue(json, IRIS_LIST);
                return list == null ? new ArrayList<>() : new ArrayList<>(list);
            }
            return fromLangChainJson(json);
        } catch (Exception e) {
            try {
                return fromLangChainJson(json);
            } catch (Exception ignored) {
                throw new IllegalStateException("deserialize iris chat messages failed", e);
            }
        }
    }

    public List<ChatMessage> toLangChain(List<IrisChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        List<ChatMessage> result = new ArrayList<>(messages.size());
        for (IrisChatMessage msg : messages) {
            if (msg == null || !StringUtils.hasText(msg.getRole())) {
                continue;
            }
            String role = msg.getRole().toLowerCase();
            switch (role) {
                case "user" -> {
                    String content = resolveModelText(msg);
                    // Never drop a user turn from the window — empty modelText would erase history.
                    if (!StringUtils.hasText(content) && StringUtils.hasText(msg.getUiText())) {
                        content = msg.getUiText().trim();
                    }
                    if (!StringUtils.hasText(content) && msg.getAttachment() != null) {
                        content = formatFileMeta(msg.getAttachment());
                    }
                    if (!StringUtils.hasText(content)) {
                        content = "(empty)";
                    }
                    result.add(UserMessage.from(content));
                }
                case "assistant" -> {
                    String text = msg.getModelText() == null ? "" : msg.getModelText();
                    List<dev.langchain4j.agent.tool.ToolExecutionRequest> requests =
                            toLcToolRequests(msg.getToolRequests());
                    if (requests != null && !requests.isEmpty()) {
                        // Must preserve tool calls; empty text is valid for tool-only AiMessages.
                        result.add(AiMessage.from(text, requests));
                    } else if (StringUtils.hasText(text)) {
                        result.add(AiMessage.from(text));
                    }
                }
                case "tool" -> {
                    String text = msg.getModelText() == null ? "" : msg.getModelText();
                    String toolId = StringUtils.hasText(msg.getToolId()) ? msg.getToolId() : "unknown";
                    String toolName = StringUtils.hasText(msg.getToolName()) ? msg.getToolName() : "unknown";
                    result.add(dev.langchain4j.data.message.ToolExecutionResultMessage.from(
                            toolId, toolName, text));
                }
                case "system" -> {
                    String content = msg.getModelText() == null ? "" : msg.getModelText();
                    if (StringUtils.hasText(content)) {
                        result.add(SystemMessage.from(content));
                    }
                }
                default -> {
                }
            }
        }
        return result;
    }

    private static List<dev.langchain4j.agent.tool.ToolExecutionRequest> toLcToolRequests(
            List<com.iris.agent.domain.dto.IrisToolRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        List<dev.langchain4j.agent.tool.ToolExecutionRequest> out = new ArrayList<>(requests.size());
        for (com.iris.agent.domain.dto.IrisToolRequest req : requests) {
            if (req == null || !StringUtils.hasText(req.getName())) {
                continue;
            }
            out.add(dev.langchain4j.agent.tool.ToolExecutionRequest.builder()
                    .id(req.getId())
                    .name(req.getName())
                    .arguments(req.getArguments() == null ? "{}" : req.getArguments())
                    .build());
        }
        return out;
    }

    private static List<com.iris.agent.domain.dto.IrisToolRequest> fromLcToolRequests(
            List<dev.langchain4j.agent.tool.ToolExecutionRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return null;
        }
        List<com.iris.agent.domain.dto.IrisToolRequest> out = new ArrayList<>(requests.size());
        for (dev.langchain4j.agent.tool.ToolExecutionRequest req : requests) {
            if (req == null) {
                continue;
            }
            out.add(com.iris.agent.domain.dto.IrisToolRequest.builder()
                    .id(req.id())
                    .name(req.name())
                    .arguments(req.arguments())
                    .build());
        }
        return out.isEmpty() ? null : out;
    }

    /** Model-facing text: stored modelText, else synthesize from attachment. */
    public static String resolveModelText(IrisChatMessage msg) {
        if (msg == null) {
            return "";
        }
        // Tool results must stay verbatim for the next LLM round — never synthesize/strip.
        if ("tool".equalsIgnoreCase(msg.getRole())) {
            return msg.getModelText() == null ? "" : msg.getModelText();
        }
        java.util.List<IrisChatFile> files = msg.allAttachments();
        if (StringUtils.hasText(msg.getModelText())) {
            return ensureFileMetaInContent(msg.getModelText().trim(), files);
        }
        return synthesizeFilePrompt(files);
    }

    public static String synthesizeFilePrompt(IrisChatFile file) {
        if (file == null || file.getFileId() == null) {
            return "";
        }
        return synthesizeFilePrompt(java.util.List.of(file));
    }

    public static String synthesizeFilePrompt(java.util.List<IrisChatFile> files) {
        java.util.List<IrisChatFile> valid = validFiles(files);
        if (valid.isEmpty()) {
            return "";
        }
        if (valid.size() == 1) {
            IrisChatFile file = valid.get(0);
            return "\u7528\u6237\u4e0a\u4f20\u4e86\u6587\u4ef6\uff08\u5c1a\u672a\u8bf4\u660e\u5177\u4f53\u64cd\u4f5c\uff09\u3002"
                    + formatFileMeta(file)
                    + "\u3002\u8bf7\u5148\u8be2\u95ee\u7528\u6237\u60f3\u505a\u4ec0\u4e48\uff08\u4f8b\u5982\uff1a\u8bc6\u522b\u6458\u8981\u3001\u57fa\u4e8e\u5185\u5bb9\u95ee\u7b54\u3001\u521b\u5efa\u8349\u7a3f\u3001\u521b\u5efa\u5e76\u63d0\u4ea4\u5ba1\u6838\uff09\uff0c"
                    + "\u5e76\u786e\u8ba4\u6807\u9898\u3001\u6587\u6863\u7c7b\u578b\uff08\u9ed8\u8ba4\u300c\u901a\u7528\u300d\uff09\u7b49\u7f3a\u5931\u4fe1\u606f\uff1b"
                    + "\u5728\u7528\u6237\u660e\u786e\u786e\u8ba4\u524d\uff0c\u4e0d\u8981\u8c03\u7528\u521b\u5efa\u6216\u63d0\u4ea4\u5de5\u5177\u3002";
        }
        StringBuilder metas = new StringBuilder();
        for (int i = 0; i < valid.size(); i++) {
            if (i > 0) {
                metas.append("; ");
            }
            metas.append("[").append(i + 1).append("] ").append(formatFileMeta(valid.get(i)));
        }
        return "\u7528\u6237\u4e0a\u4f20\u4e86" + valid.size() + "\u4e2a\u6587\u4ef6\uff08\u5c1a\u672a\u8bf4\u660e\u5177\u4f53\u64cd\u4f5c\uff09\u3002"
                + metas
                + "\u3002\u9ed8\u8ba4\u89c6\u4e3a\u7528\u6237\u60f3\u521b\u5efa\u5de5\u5355\uff08\u591a\u9644\u4ef6\uff09\u3002"
                + "\u8bf7\u5148\u7b80\u8981\u5217\u51fa\u9644\u4ef6\uff0c\u518d\u7ed9\u51fa\u5de5\u5355\u5efa\u8bae\uff1a\u6807\u9898\u3001\u7c7b\u578b\u3001\u4f18\u5148\u7ea7\u3001\u7533\u8bf7\u63cf\u8ff0\u8981\u70b9\uff0c"
                + "\u5e76\u8be2\u95ee\u662f\u300c\u521b\u5efa\u8349\u7a3f\u300d\u8fd8\u662f\u300c\u521b\u5efa\u5e76\u63d0\u4ea4\u300d\uff1b"
                + "\u4e0d\u8981\u5f15\u5bfc\u6587\u6863\u6458\u8981/\u6587\u6863\u8349\u7a3f/\u6587\u6863\u5ba1\u6838\u83dc\u5355\u3002"
                + "\u82e5\u9700\u6839\u636e\u6b63\u6587\u51dd\u7ec3\u6807\u9898\u6216\u63cf\u8ff0\uff0c\u53ef\u5148 recognizeDocuments \u518d\u7ed9\u5efa\u8bae\uff1b"
                + "\u5728\u7528\u6237\u660e\u786e\u786e\u8ba4\u524d\uff0c\u4e0d\u8981\u8c03\u7528 createTicket / submitTicket\u3002";
    }

    public static String formatFileMeta(IrisChatFile file) {
        if (file == null || file.getFileId() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("fileId=").append(file.getFileId());
        if (StringUtils.hasText(file.getOriginalName())) {
            sb.append(", originalName=").append(file.getOriginalName());
        }
        if (StringUtils.hasText(file.getContentType())) {
            sb.append(", contentType=").append(file.getContentType());
        }
        if (file.getFileSize() != null) {
            sb.append(", fileSize=").append(file.getFileSize());
        }
        if (StringUtils.hasText(file.getAccessUrl()) && !file.getAccessUrl().startsWith("blob:")) {
            sb.append(", accessUrl=").append(file.getAccessUrl());
        }
        return sb.toString();
    }

    public static String ensureFileMetaInContent(String content, IrisChatFile file) {
        return ensureFileMetaInContent(content, file == null ? java.util.List.of() : java.util.List.of(file));
    }

    public static String ensureFileMetaInContent(String content, java.util.List<IrisChatFile> files) {
        java.util.List<IrisChatFile> valid = validFiles(files);
        if (valid.isEmpty()) {
            return content == null ? "" : content;
        }
        String base = content == null ? "" : content.trim();
        if (!StringUtils.hasText(base)) {
            return synthesizeFilePrompt(valid);
        }
        StringBuilder out = new StringBuilder(base);
        for (IrisChatFile file : valid) {
            if (base.contains("fileId=" + file.getFileId()) || out.toString().contains("fileId=" + file.getFileId())) {
                continue;
            }
            // Explicit Chinese hint so the model treats this turn as already having an upload.
            out.append("\n[session-file] \u672c\u8f6e\u5df2\u9644\u5e26\u4e0a\u4f20\u6587\u4ef6\uff08\u53ef\u76f4\u63a5\u4f7f\u7528\uff0c\u4e0d\u8981\u518d\u95ee\u662f\u5426\u5df2\u4e0a\u4f20\uff09\uff1a")
                    .append(formatFileMeta(file));
        }
        return out.toString();
    }

    private static java.util.List<IrisChatFile> validFiles(java.util.List<IrisChatFile> files) {
        if (files == null || files.isEmpty()) {
            return java.util.List.of();
        }
        java.util.List<IrisChatFile> valid = new java.util.ArrayList<>();
        java.util.LinkedHashSet<Long> seen = new java.util.LinkedHashSet<>();
        for (IrisChatFile f : files) {
            if (f == null || f.getFileId() == null || !seen.add(f.getFileId())) {
                continue;
            }
            valid.add(f);
        }
        return valid;
    }

    /**
     * Project LangChain window back to Iris turns.
     * Preserve uiText + attachment by user/assistant order (not brittle content equality).
     */
    public List<IrisChatMessage> mergeFromLangChain(List<IrisChatMessage> previous,
                                                    List<ChatMessage> latest,
                                                    Pending pending) {
        List<IrisChatMessage> prev = previous == null ? List.of() : previous;
        List<ChatMessage> lc = latest == null ? List.of() : latest;

        List<IrisChatMessage> prevUser = new ArrayList<>();
        List<IrisChatMessage> prevAssistant = new ArrayList<>();
        for (IrisChatMessage old : prev) {
            if (old == null || !StringUtils.hasText(old.getRole())) {
                continue;
            }
            String r = old.getRole().toLowerCase();
            if ("user".equals(r)) {
                prevUser.add(old);
            } else if ("assistant".equals(r)
                    && (old.getToolRequests() == null || old.getToolRequests().isEmpty())) {
                // Index only final assistant replies (no tool calls) for UI remapping.
                prevAssistant.add(old);
            }
        }
        int userIdx = 0;
        int assistantIdx = 0;

        List<IrisChatMessage> merged = new ArrayList<>();
        for (ChatMessage message : lc) {
            // Round-trip tool results — dropping them is the root cause of recognizeDocument loops:
            // MessageWindowChatMemory reloads from Redis after every add, so the model never sees
            // the previous tool output and calls the same tool again.
            if (message instanceof dev.langchain4j.data.message.ToolExecutionResultMessage toolMessage) {
                merged.add(IrisChatMessage.builder()
                        .role("tool")
                        .toolId(toolMessage.id())
                        .toolName(toolMessage.toolName())
                        .modelText(toolMessage.text() == null ? "" : toolMessage.text())
                        .uiText("")
                        .createdAt(System.currentTimeMillis())
                        .build());
                continue;
            }

            // SystemMessage must round-trip: MessageWindowChatMemory reloads from Redis after
            // every add(); dropping it here means AiServices never sends the system prompt to the model.
            if (message instanceof SystemMessage systemMessage) {
                String content = systemMessage.text() == null ? "" : systemMessage.text();
                if (StringUtils.hasText(content)) {
                    merged.add(IrisChatMessage.builder()
                            .role("system")
                            .modelText(content)
                            .uiText("")
                            .createdAt(System.currentTimeMillis())
                            .build());
                }
                continue;
            }

            String role = RedisChatMemoryStore.toUiRole(message);
            if (!"user".equals(role) && !"assistant".equals(role)) {
                continue;
            }
            String text = RedisChatMemoryStore.extractText(message);
            List<com.iris.agent.domain.dto.IrisToolRequest> toolRequests = null;
            if (message instanceof AiMessage aiMessage) {
                toolRequests = fromLcToolRequests(aiMessage.toolExecutionRequests());
            }
            boolean hasTools = toolRequests != null && !toolRequests.isEmpty();
            // Keep tool-call AiMessages even when text is empty.
            if ("assistant".equals(role) && !StringUtils.hasText(text) && !hasTools) {
                continue;
            }
            if ("user".equals(role) && looksLikeExtractDump(text)) {
                text = "";
            }

            String uiText = null;
            IrisChatFile attachment = null;
            java.util.List<IrisChatFile> attachments = null;
            if ("user".equals(role) && userIdx < prevUser.size()) {
                IrisChatMessage old = prevUser.get(userIdx++);
                uiText = old.getUiText();
                attachment = old.getAttachment();
                attachments = old.getAttachments();
            } else if ("assistant".equals(role) && !hasTools && assistantIdx < prevAssistant.size()) {
                // Only map UI from previous final assistant turns (skip tool-call intermediates).
                IrisChatMessage old = prevAssistant.get(assistantIdx++);
                uiText = old.getUiText();
                attachment = old.getAttachment();
                attachments = old.getAttachments();
            }

            if ("assistant".equals(role)) {
                if (hasTools) {
                    // Intermediate tool-call turn: never show in UI.
                    uiText = "";
                } else {
                    uiText = com.iris.agent.util.AssistantTextSanitizer.sanitizeVisible(text);
                }
            }

            IrisChatMessage iris = IrisChatMessage.builder()
                    .role(role)
                    .modelText(text)
                    .uiText(uiText)
                    .attachment(attachment)
                    .attachments(attachments)
                    .toolRequests(toolRequests)
                    .createdAt(System.currentTimeMillis())
                    .build();
            merged.add(iris);
        }

        if (pending != null && pending.getFiles() != null && !pending.getFiles().isEmpty()) {
            for (int i = merged.size() - 1; i >= 0; i--) {
                IrisChatMessage msg = merged.get(i);
                if (!"user".equalsIgnoreCase(msg.getRole())) {
                    continue;
                }
                msg.setAllAttachments(pending.getFiles());
                // UI: only what the user typed (may be empty -> file card only).
                if (pending.getDisplayContent() != null) {
                    msg.setUiText(pending.getDisplayContent());
                } else if (msg.getUiText() == null) {
                    msg.setUiText("");
                }
                msg.setModelText(ensureFileMetaInContent(msg.getModelText(), pending.getFiles()));
                break;
            }
        }

        // Recover attachment from modelText when index remap missed it (file-only turns).
        for (IrisChatMessage msg : merged) {
            if (msg == null || !"user".equalsIgnoreCase(msg.getRole())) {
                continue;
            }
            if (msg.allAttachments().isEmpty()) {
                java.util.List<IrisChatFile> parsed = tryParseFilesFromContent(msg.getModelText());
                if (!parsed.isEmpty()) {
                    msg.setAllAttachments(parsed);
                }
            }
            if (msg.getUiText() == null) {
                if (!msg.allAttachments().isEmpty() || looksLikeInternalFilePrompt(msg.getModelText())) {
                    msg.setUiText("");
                } else {
                    msg.setUiText(msg.getModelText() == null ? "" : msg.getModelText());
                }
            }
        }
        for (IrisChatMessage msg : merged) {
            if (msg == null) {
                continue;
            }
            if ("assistant".equalsIgnoreCase(msg.getRole()) && msg.getUiText() == null) {
                msg.setUiText(msg.getModelText() == null ? "" : msg.getModelText());
            }
        }
        // Do NOT collapse consecutive assistants — that permanently deletes real history.
        return merged;
    }

    /** Best-effort recover file card metadata embedded in modelText (fileId=…, originalName=…). */
    public static IrisChatFile tryParseFileFromContent(String text) {
        java.util.List<IrisChatFile> files = tryParseFilesFromContent(text);
        return files.isEmpty() ? null : files.get(0);
    }

    /** Recover all fileId=… blocks from modelText (supports multi-attach turns). */
    public static java.util.List<IrisChatFile> tryParseFilesFromContent(String text) {
        if (!StringUtils.hasText(text)) {
            return java.util.List.of();
        }
        java.util.regex.Matcher idMatcher = java.util.regex.Pattern
                .compile("(?i)fileId\\s*=\\s*(\\d+)")
                .matcher(text);
        java.util.LinkedHashMap<Long, IrisChatFile> byId = new java.util.LinkedHashMap<>();
        while (idMatcher.find()) {
            Long fileId;
            try {
                fileId = Long.parseLong(idMatcher.group(1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (byId.containsKey(fileId)) {
                continue;
            }
            int from = idMatcher.start();
            int to = Math.min(text.length(), idMatcher.end() + 280);
            String slice = text.substring(from, to);
            String originalName = null;
            java.util.regex.Matcher nameMatcher = java.util.regex.Pattern
                    .compile("(?i)originalName\\s*=\\s*([^,;\\]\\n]+)")
                    .matcher(slice);
            if (nameMatcher.find()) {
                originalName = nameMatcher.group(1).trim();
            }
            String contentType = null;
            java.util.regex.Matcher typeMatcher = java.util.regex.Pattern
                    .compile("(?i)contentType\\s*=\\s*([^,;\\]\\n]+)")
                    .matcher(slice);
            if (typeMatcher.find()) {
                contentType = typeMatcher.group(1).trim();
            }
            Long fileSize = null;
            java.util.regex.Matcher sizeMatcher = java.util.regex.Pattern
                    .compile("(?i)fileSize\\s*=\\s*(\\d+)")
                    .matcher(slice);
            if (sizeMatcher.find()) {
                try {
                    fileSize = Long.parseLong(sizeMatcher.group(1));
                } catch (NumberFormatException ignored) {
                    // ignore
                }
            }
            String accessUrl = null;
            java.util.regex.Matcher urlMatcher = java.util.regex.Pattern
                    .compile("(?i)accessUrl\\s*=\\s*([^,;\\]\\n]+)")
                    .matcher(slice);
            if (urlMatcher.find()) {
                accessUrl = urlMatcher.group(1).trim();
                if (accessUrl.startsWith("blob:")) {
                    accessUrl = null;
                }
            }
            byId.put(fileId, IrisChatFile.builder()
                    .fileId(fileId)
                    .originalName(originalName)
                    .contentType(contentType)
                    .fileSize(fileSize)
                    .accessUrl(accessUrl)
                    .build());
        }
        return new java.util.ArrayList<>(byId.values());
    }

    private List<IrisChatMessage> fromLangChainJson(String json) {
        List<ChatMessage> legacy = ChatMessageDeserializer.messagesFromJson(json);
        List<IrisChatMessage> result = new ArrayList<>();
        if (legacy == null) {
            return result;
        }
        for (ChatMessage message : legacy) {
            String role = RedisChatMemoryStore.toUiRole(message);
            String text = RedisChatMemoryStore.extractText(message);
            if (!StringUtils.hasText(text) && !"system".equals(role)) {
                continue;
            }
            boolean internal = looksLikeInternalFilePrompt(text);
            result.add(IrisChatMessage.builder()
                    .role(role)
                    .modelText(text)
                    .uiText(internal ? "" : text)
                    .createdAt(System.currentTimeMillis())
                    .build());
        }
        return result;
    }

    public static boolean looksLikeExtractDump(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String t = text.trim();
        // Only marker-based: never treat long assistant replies as OCR dumps (that hid history).
        return t.contains("【文档正文】")
                || t.contains("【OCR")
                || t.contains("OCR识别")
                || t.contains("【扫描页")
                || t.contains("structure=MIXED")
                || t.contains("structure=TEXT");
    }

    public static boolean looksLikeInternalFilePrompt(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String t = text.trim();
        return t.contains("尚未说明具体操作")
                || t.contains("请先询问用户想做什么")
                || t.contains("no operation yet")
                || t.contains("[会话附件]")
                || t.contains("[session-file]")
                || (t.contains("fileId=") && (t.contains("请基于已上传文件") || t.contains("Ask the user")));
    }
}