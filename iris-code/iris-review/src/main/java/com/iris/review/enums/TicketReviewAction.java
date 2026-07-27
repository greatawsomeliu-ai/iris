package com.iris.review.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum TicketReviewAction {
    SUBMIT("SUBMIT", "提交"),
    FIRST_APPROVE("FIRST_APPROVE", "初审通过"),
    FIRST_REJECT("FIRST_REJECT", "初审驳回"),
    SECOND_APPROVE("SECOND_APPROVE", "复审通过"),
    SECOND_REJECT("SECOND_REJECT", "复审驳回"),
    APPROVE("APPROVE", "通过"),
    REJECT("REJECT", "驳回"),
    CANCEL("CANCEL", "撤销"),
    ARCHIVE("ARCHIVE", "归档"),
    REASSIGN("REASSIGN", "转审");

    @EnumValue
    @JsonValue
    private final String code;
    private final String label;

    TicketReviewAction(String code, String label) {
        this.code = code;
        this.label = label;
    }
}
