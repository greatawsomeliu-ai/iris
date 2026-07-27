package com.iris.review.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketFileReviewVo {
    private Long id;
    private Long ticketId;
    private Long reviewId;
    private Long fileId;
    private String fileName;
    private String result;
    private String opinion;
    private Boolean relevanceOk;
    private LocalDateTime createTime;
}