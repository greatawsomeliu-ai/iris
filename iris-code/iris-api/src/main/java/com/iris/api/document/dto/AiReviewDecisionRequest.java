package com.iris.api.document.dto;

import lombok.Data;

/**
 * Agent AI 审核完结请求（内部 Feign）。
 */
@Data
public class AiReviewDecisionRequest {
    private Long reviewId;
    /** true=通过，false=驳回 */
    private Boolean passed;
    /** 通过时为审核意见，驳回时为驳回理由 */
    private String suggestion;
    /** 第一轮问题清单（可选，写入日志备注） */
    private String issues;
}
