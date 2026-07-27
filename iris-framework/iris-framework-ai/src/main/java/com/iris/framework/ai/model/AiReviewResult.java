package com.iris.framework.ai.model;

import lombok.Data;

@Data
public class AiReviewResult {
    private String bizType;
    private Long bizId;
    private String suggestion;
    private String riskLevel;
    private Boolean passed;
}