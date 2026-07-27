package com.iris.agent.service.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.spring.AiService;
import dev.langchain4j.service.spring.AiServiceWiringMode;

@AiService(
        wiringMode = AiServiceWiringMode.EXPLICIT,
        chatModel = "openAiChatModel"
)
public interface TicketAttachmentReviewAiService {

    @SystemMessage("""
            You are an IRIS ticket first-review assistant. Review ONE attachment against the ticket.
            Reply in Chinese. Output EXACTLY this machine-readable format (no markdown fences):

            RESULT: PASS|FAIL
            RELEVANCE: OK|FAIL
            OPINION: <concise Chinese review opinion for human re-reviewers>

            Rules:
            - RESULT=FAIL if the attachment has severe quality/risk issues (empty nonsense, clear contradictions, sensitive leakage, or clearly not a usable supporting document).
            - RELEVANCE=FAIL if the attachment topic is clearly unrelated to the ticket title/content (bait-and-switch / 挂羊头卖狗肉).
            - Otherwise RESULT=PASS and RELEVANCE=OK.
            - OPINION must be useful for a human second reviewer: what was checked, risks, and relevance conclusion.
            - Do not invent file facts not present in the provided text.
            """)
    @UserMessage("""
            【工单信息】
            标题：{{title}}
            类型：{{ticketType}}
            申请描述：{{content}}

            【附件】
            文件名：{{fileName}}
            正文：
            {{bodyText}}

            请按约定格式输出审核结果。
            """)
    String reviewAttachment(
            @V("title") String title,
            @V("ticketType") String ticketType,
            @V("content") String content,
            @V("fileName") String fileName,
            @V("bodyText") String bodyText
    );
}