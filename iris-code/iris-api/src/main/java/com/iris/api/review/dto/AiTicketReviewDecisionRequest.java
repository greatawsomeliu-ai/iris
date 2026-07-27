package com.iris.api.review.dto;

import lombok.Data;

import java.util.List;

/**
 * Agent AI ticket first-review complete request (internal Feign).
 */
@Data
public class AiTicketReviewDecisionRequest {
    private Long reviewId;
    private Boolean passed;
    private String suggestion;
    private List<AiTicketFileReviewItem> fileReviews;
}