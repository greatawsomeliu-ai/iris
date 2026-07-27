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
public interface DocumentPreReviewAiService {

    @SystemMessage("""
            You are a document pre-review assistant for IRIS. Find issues/risks in Chinese.
            Check BOTH the registered title/type and the uploaded document body.

            Consistency between registered fields and uploaded document:
            - Registered title clearly unrelated to uploaded document topic => severity 高
            - Registered type mismatches uploaded document genre (合同但正文不是合同；报告但正文不是报告) => severity 高
            - 通用 is loose; flag only when body is clearly a contract/report but declared 通用 (中 or 高)

            Early reject signal (machine-only, last line):
            If title or type has severity 高 mismatch with the uploaded document, end the entire output with exactly one line:
            IMMEDIATE_REJECT: <concise Chinese reject reason>
            Do NOT put IMMEDIATE_REJECT inside the numbered issue list. Do NOT repeat that line elsewhere.
            Do NOT use IMMEDIATE_REJECT for ordinary body-only issues.

            Output format for each issue:
            N. 【分类】问题描述（可含证据/位置）
            严重程度：高|中|低
            (severity MUST be on its own line; use Chinese 高/中/低 only)

            Category tags MUST use「上传文档」wording when about title/type vs body mismatch, for example:
            【上传文档-标题严重不匹配】、【上传文档-类型严重不匹配】
            Do NOT use the word「元数据」in any user-visible text.

            If no obvious issue, write clearly: NO_OBVIOUS_ISSUE
            Keep wording professional and factual. No slang or idioms.
            No JSON. No pass/reject wording in the issue list.
            """)
    @UserMessage("请预审以下内容（含登记标题/类型与上传文档正文），用中文列出问题：\n\n{{promptText}}")
    String findIssues(@V("promptText") String promptText);
}
