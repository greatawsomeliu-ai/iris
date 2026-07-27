package com.iris.api.review.dto;

import lombok.Data;

/**
 * AI review result for one ticket attachment.
 */
@Data
public class AiTicketFileReviewItem {
    private Long fileId;
    private String fileName;
    /** PASS / FAIL / SKIP */
    private String result;
    private String opinion;
    private Boolean relevanceOk;
}