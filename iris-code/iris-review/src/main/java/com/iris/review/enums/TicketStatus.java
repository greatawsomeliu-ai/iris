package com.iris.review.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum TicketStatus {
    DRAFT("DRAFT", "草稿"),
    IN_REVIEW("IN_REVIEW", "审核中"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已驳回"),
    ARCHIVED("ARCHIVED", "已归档"),
    /** 兼容旧数据，视同已归档 */
    CLOSED("CLOSED", "已归档");

    @EnumValue
    @JsonValue
    private final String code;
    private final String label;

    TicketStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public boolean isArchived() {
        return this == ARCHIVED || this == CLOSED;
    }
}
