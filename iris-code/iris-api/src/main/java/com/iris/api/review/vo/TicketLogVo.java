package com.iris.api.review.vo;

import lombok.Data;

@Data
public class TicketLogVo {
    private Long id;
    private Long reviewId;
    private Long ticketId;
    private String action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private String createTime;
}