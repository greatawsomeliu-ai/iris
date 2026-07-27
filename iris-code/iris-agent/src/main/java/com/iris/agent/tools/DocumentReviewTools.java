package com.iris.agent.tools;

import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.api.document.feign.DocumentReviewFeignClient;
import com.iris.framework.common.model.ResultUtils;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 终审 AI 可调用的 Document 远程审核工具。
 */
@Component("documentReviewTools")
@RequiredArgsConstructor
@Slf4j
public class DocumentReviewTools {

    private final DocumentReviewFeignClient documentReviewFeignClient;

    @Tool("Approve the review task: mark as passed and archive the document. Call this when the document should pass.")
    public String approveReview(Long reviewId, String suggestion, String issues) {
        if (reviewId == null) {
            return "ERROR: reviewId is required";
        }
        AiReviewDecisionRequest request = new AiReviewDecisionRequest();
        request.setReviewId(reviewId);
        request.setPassed(true);
        request.setSuggestion(StringUtils.hasText(suggestion) ? suggestion : "AI 审核通过，已自动归档");
        request.setIssues(stripMachineMarkers(issues));
        ResultUtils.unwrap(documentReviewFeignClient.completeByAi(request));
        log.info("tool approveReview ok, reviewId={}", reviewId);
        return "OK: approved reviewId=" + reviewId;
    }

    @Tool("Reject the review task: mark as rejected. rejectReason is required. Call this when the document should fail.")
    public String rejectReview(Long reviewId, String rejectReason, String issues) {
        if (reviewId == null) {
            return "ERROR: reviewId is required";
        }
        if (!StringUtils.hasText(rejectReason)) {
            return "ERROR: rejectReason is required";
        }
        String reason = rejectReason.trim()
                .replaceFirst("(?i)^\\s*IMMEDIATE_REJECT\\s*[:：]\\s*", "")
                .trim();
        if (!StringUtils.hasText(reason)) {
            return "ERROR: rejectReason is required";
        }
        AiReviewDecisionRequest request = new AiReviewDecisionRequest();
        request.setReviewId(reviewId);
        request.setPassed(false);
        request.setSuggestion(reason);
        request.setIssues(stripMachineMarkers(issues));
        ResultUtils.unwrap(documentReviewFeignClient.completeByAi(request));
        log.info("tool rejectReview ok, reviewId={}", reviewId);
        return "OK: rejected reviewId=" + reviewId;
    }

    /** 机器流水线标记不得写入用户可见审核备注 */
    private static String stripMachineMarkers(String issues) {
        if (!StringUtils.hasText(issues)) {
            return issues;
        }
        return issues.replaceAll("(?im)^\\s*IMMEDIATE_REJECT\\s*[:：].*$", "")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }
}
