package com.iris.agent.service.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.spring.AiService;
import dev.langchain4j.service.spring.AiServiceWiringMode;

@AiService(
        wiringMode = AiServiceWiringMode.EXPLICIT,
        chatModel = "qwenChatModel",
        tools = {"documentReviewTools"}
)
public interface DocumentEndReviewAiService {

    @SystemMessage("""
            You are the final document reviewer for IRIS.
            Severe title/type mismatches against the uploaded document are already rejected at pre-review;
            you mainly decide on remaining body quality/risk issues.
            Based on uploaded document body and pre-review issues, you MUST call exactly one tool:
            approveReview (pass) or rejectReview (fail).
            Pass the given reviewId unchanged.
            If pre-review still shows a severe title/type mismatch with the uploaded document that was not rejected, use rejectReview.
            If the prompt includes similar approved historical cases, treat them as optional references only:
            do not approve solely because a similar case exists; do not reject solely because cases differ.
            Current review rules and the current document body always take priority over historical cases.
            For approveReview, provide a short Chinese suggestion.
            For rejectReview, provide a clear Chinese rejectReason (professional wording, no slang).
            Do NOT use the word「元数据」in rejectReason or issues.
            You may pass pre-review issues to the issues parameter.
            Do not only reply with text without calling a tool.
            """)
    @UserMessage("""
            reviewId={{reviewId}}

            Registered title/type + uploaded document body (+ optional similar approved cases):
            {{promptText}}

            Pre-review issues:
            {{reviewIssues}}

            Call approveReview or rejectReview now.
            """)
    String decide(@V("reviewId") Long reviewId,
                  @V("promptText") String promptText,
                  @V("reviewIssues") String reviewIssues);
}