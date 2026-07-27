package com.iris.review.domain.vo;

import com.iris.review.enums.TicketStatus;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class TicketVo {
    private Long id;
    private String ticketNo;
    private String title;
    private String content;
    private String ticketType;
    private String priority;
    private TicketStatus status;
    private Long fileId;
    private List<Long> fileIds;
    private Long applicantId;
    private String applicantName;
    private Long currentReviewId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}