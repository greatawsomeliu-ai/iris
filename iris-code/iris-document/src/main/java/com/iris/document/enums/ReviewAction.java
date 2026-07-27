package com.iris.document.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum ReviewAction {
    SUBMIT("SUBMIT", "提交"),
    APPROVE("APPROVE", "通过"),
    REJECT("REJECT", "驳回"),
    CANCEL("CANCEL", "撤销"),
    REASSIGN("REASSIGN", "转审");

    @EnumValue
    @JsonValue
    private final String code;
    private final String label;

    ReviewAction(String code, String label) {
        this.code = code;
        this.label = label;
    }
}
