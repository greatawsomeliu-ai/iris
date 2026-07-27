package com.iris.agent.service;

import com.iris.agent.domain.dto.IrisChatFile;
import com.iris.agent.domain.enums.AgentIntent;
import com.iris.agent.memory.AgentChatAttachmentHolder;
import com.iris.agent.service.agent.AgentHandler;
import com.iris.agent.service.ai.IntentClassifierAiService;
import dev.langchain4j.service.TokenStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Classifies intent, then dispatches to the matching {@link AgentHandler} strategy.
 */
@Slf4j
@Service
public class AgentRouterService {

    private final IntentClassifierAiService intentClassifierAiService;
    private final Map<AgentIntent, AgentHandler> handlers;
    private final AgentHandler fallbackHandler;

    public AgentRouterService(IntentClassifierAiService intentClassifierAiService,
                              List<AgentHandler> agentHandlers) {
        this.intentClassifierAiService = intentClassifierAiService;
        this.handlers = new EnumMap<>(AgentIntent.class);
        for (AgentHandler handler : agentHandlers) {
            AgentHandler previous = this.handlers.put(handler.support(), handler);
            if (previous != null) {
                throw new IllegalStateException("Duplicate AgentHandler for intent: " + handler.support());
            }
        }
        this.fallbackHandler = this.handlers.get(AgentIntent.QA);
        if (this.fallbackHandler == null) {
            throw new IllegalStateException("Missing QA AgentHandler fallback");
        }
    }

    public AgentIntent classify(String memoryId, String userMessage) {
        String text = userMessage == null ? "" : userMessage.trim();
        if (looksLikeTicketOp(text)) {
            return AgentIntent.TICKET;
        }
        if (looksLikeDocumentOp(text)) {
            return AgentIntent.DOCUMENT;
        }
        AgentChatAttachmentHolder.Pending pending =
                memoryId == null ? null : AgentChatAttachmentHolder.get(memoryId);
        int attachCount = pending == null || pending.getFiles() == null ? 0 : pending.getFiles().size();
        if (attachCount >= 2) {
            return AgentIntent.TICKET;
        }
        if (attachCount == 1) {
            return AgentIntent.DOCUMENT;
        }
        if (!StringUtils.hasText(text)) {
            return AgentIntent.QA;
        }
        try {
            String raw = intentClassifierAiService.classify(text);
            AgentIntent intent = AgentIntent.fromRaw(raw);
            log.debug("agent intent={} raw={}", intent, raw);
            return intent;
        } catch (Exception e) {
            log.warn("intent classify failed, fallback QA: {}", e.getMessage());
            return AgentIntent.QA;
        }
    }

    public String chat(String memoryId, String userMessage) {
        String msg = requireUserText(memoryId, userMessage);
        return resolve(memoryId, msg).chat(memoryId, msg);
    }

    public TokenStream chatStream(String memoryId, String userMessage) {
        String msg = requireUserText(memoryId, userMessage);
        return resolve(memoryId, msg).chatStream(memoryId, msg);
    }

    private AgentHandler resolve(String memoryId, String userMessage) {
        AgentIntent intent = classify(memoryId, userMessage);
        AgentHandler handler = handlers.getOrDefault(intent, fallbackHandler);
        log.info("route intent={} handler={} memoryId={}",
                intent, handler.getClass().getSimpleName(), memoryId);
        return handler;
    }

    private static String requireUserText(String memoryId, String userMessage) {
        AgentChatAttachmentHolder.Pending pending =
                memoryId == null ? null : AgentChatAttachmentHolder.get(memoryId);
        List<IrisChatFile> attached =
                pending == null ? List.of() : pending.getFiles();

        if (StringUtils.hasText(userMessage)) {
            return com.iris.agent.memory.IrisChatMessageCodec.ensureFileMetaInContent(
                    userMessage.trim(), attached);
        }
        if (!attached.isEmpty()) {
            return com.iris.agent.memory.IrisChatMessageCodec.synthesizeFilePrompt(attached);
        }
        throw new IllegalArgumentException("消息不能为空");
    }

    public static boolean looksLikeTicketOp(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String t = text.toLowerCase(Locale.ROOT);
        return t.contains("创建工单")
                || t.contains("提交工单")
                || t.contains("工单草稿")
                || t.contains("我的工单")
                || t.contains("工单列表")
                || t.contains("撤销工单")
                || t.contains("取消工单")
                || t.contains("工单详情")
                || t.contains("查工单")
                || t.contains("查询工单")
                || t.contains("ticket")
                || (t.contains("工单") && (t.contains("创建") || t.contains("提交") || t.contains("撤销")
                || t.contains("查询") || t.contains("列表") || t.contains("帮我")));
    }

    public static boolean looksLikeDocumentOp(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("fileid=") || t.contains("fileid：") || t.contains("file_id")
                || t.contains("accessurl=") || t.contains("[会话附件]")) {
            return true;
        }
        return t.contains("创建文档")
                || t.contains("创建并提交")
                || t.contains("创建草稿")
                || t.contains("提交文档")
                || t.contains("提交审核")
                || t.contains("撤销")
                || t.contains("审核一下")
                || t.contains("帮我审核")
                || t.contains("预审")
                || t.contains("上传")
                || t.contains("文档列表")
                || t.contains("我的文档")
                || t.contains("通过审核")
                || t.contains("驳回")
                || t.contains("识别")
                || t.contains("ocr")
                || t.contains("摘要")
                || t.contains("建议标题")
                || t.contains("用这个标题")
                || t.contains("按这个标题")
                || t.contains("确认创建")
                || t.contains("可以创建")
                || t.equals("创建")
                || t.equals("提交")
                || t.equals("可以")
                || t.equals("确认")
                || t.equals("好的")
                || t.equals("同意")
                || t.contains("就用这个")
                || t.contains("按建议")
                || t.contains("尚未说明具体操作")
                || t.contains("文件名")
                || t.contains("文件链接")
                || t.contains("文件id")
                || t.contains("刚才的文件")
                || t.contains("上传的文件")
                || t.contains("这个文件")
                || t.contains("这个pdf");
    }
}
