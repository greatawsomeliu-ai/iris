package com.iris.review.domain.vo;

import com.iris.review.enums.TicketReviewAction;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketLogVo {
    private Long id;
    private Long reviewId;
    private Long ticketId;
    private TicketReviewAction action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private LocalDateTime createTime;
}