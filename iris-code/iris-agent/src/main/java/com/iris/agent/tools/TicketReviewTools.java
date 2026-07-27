package com.iris.agent.tools;

import com.iris.api.review.dto.AiTicketFileReviewItem;
import com.iris.api.review.dto.AiTicketReviewDecisionRequest;
import com.iris.api.review.feign.TicketReviewFeignClient;
import com.iris.framework.common.model.ResultUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

@Component("ticketReviewTools")
@RequiredArgsConstructor
@Slf4j
public class TicketReviewTools {

    private final TicketReviewFeignClient ticketReviewFeignClient;

    public String completeFirstReview(Long reviewId,
                                      boolean passed,
                                      String suggestion,
                                      List<AiTicketFileReviewItem> fileReviews) {
        if (reviewId == null) {
            return "ERROR: reviewId is required";
        }
        if (!passed && !StringUtils.hasText(suggestion)) {
            return "ERROR: suggestion is required for reject";
        }
        AiTicketReviewDecisionRequest request = new AiTicketReviewDecisionRequest();
        request.setReviewId(reviewId);
        request.setPassed(passed);
        request.setSuggestion(StringUtils.hasText(suggestion)
                ? suggestion.trim()
                : (passed ? "AI 初审通过" : null));
        request.setFileReviews(fileReviews);
        ResultUtils.unwrap(ticketReviewFeignClient.completeByAi(request));
        log.info("ticket first review completed, reviewId={}, passed={}", reviewId, passed);
        return "OK: reviewId=" + reviewId + ", passed=" + passed;
    }
}