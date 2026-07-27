package com.iris.api.review.vo;

import lombok.Data;

import java.util.List;

@Data
public class TicketVo {
    private Long id;
    private String ticketNo;
    private String title;
    private String content;
    private String ticketType;
    private String priority;
    private String status;
    private Long fileId;
    private List<Long> fileIds;
    private Long applicantId;
    private String applicantName;
    private Long currentReviewId;
    private String createTime;
    private String updateTime;
}