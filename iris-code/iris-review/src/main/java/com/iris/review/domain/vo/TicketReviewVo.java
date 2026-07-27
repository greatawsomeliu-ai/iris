package com.iris.review.domain.vo;

import com.iris.review.enums.TicketReviewStatus;
import com.iris.review.enums.TicketStatus;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class TicketReviewVo {
    private Long id;
    private String reviewNo;
    private Long ticketId;
    private String ticketNo;
    private String ticketTitle;
    private String content;
    private String ticketType;
    private String priority;
    private TicketStatus ticketStatus;
    private Long fileId;
    private List<Long> fileIds;
    private Long applicantId;
    private String applicantName;
    private TicketReviewStatus status;
    private String stage;
    private Long submitterId;
    private String submitterName;
    private Long reviewerId;
    private String reviewerName;
    private String comment;
    private LocalDateTime submitTime;
    private LocalDateTime finishTime;
    private List<TicketFileReviewVo> fileReviews;
}