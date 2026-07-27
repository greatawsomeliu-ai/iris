package com.iris.document.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum ReviewTaskStatus {
    PENDING("PENDING", "待审核"),
    APPROVED("APPROVED", "已通过"),
    REJECTED("REJECTED", "已驳回"),
    CANCELLED("CANCELLED", "已撤销");

    @EnumValue
    @JsonValue
    private final String code;
    private final String label;

    ReviewTaskStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }
}
