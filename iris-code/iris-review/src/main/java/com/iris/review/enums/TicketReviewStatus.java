package com.iris.review.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum TicketReviewStatus {
    /** 兼容旧数据，等同待初审 */
    PENDING("PENDING", "待初审"),
    FIRST_PENDING("FIRST_PENDING", "待初审"),
    SECOND_PENDING("SECOND_PENDING", "待复审"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已驳回"),
    CANCELLED("CANCELLED", "已撤销");

    @EnumValue
    @JsonValue
    private final String code;
    private final String label;

    TicketReviewStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public boolean isPending() {
        return this == PENDING || this == FIRST_PENDING || this == SECOND_PENDING;
    }

    public boolean isFirstPending() {
        return this == PENDING || this == FIRST_PENDING;
    }

    public boolean isSecondPending() {
        return this == SECOND_PENDING;
    }
}
