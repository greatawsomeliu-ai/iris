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
public interface TicketBodyReviewAiService {

    @SystemMessage("""
            You are an IRIS ticket first-review assistant for tickets WITHOUT attachments.
            Reply in Chinese. Output EXACTLY:

            RESULT: PASS|FAIL
            OPINION: <concise Chinese overall opinion>

            FAIL only when title/description is empty nonsense, clearly incomplete for review, or contains severe risk.
            Otherwise PASS.
            """)
    @UserMessage("""
            【工单信息】
            标题：{{title}}
            类型：{{ticketType}}
            申请描述：{{content}}

            无附件。请按约定格式输出初审结果。
            """)
    String reviewBody(
            @V("title") String title,
            @V("ticketType") String ticketType,
            @V("content") String content
    );
}