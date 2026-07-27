package com.iris.review.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.review.enums.TicketReviewStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rev_ticket_review")
public class RevTicketReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String reviewNo;
    private Long ticketId;
    private TicketReviewStatus status;
    private Long submitterId;
    private String submitterName;
    private Long reviewerId;
    private String reviewerName;
    private String comment;
    private LocalDateTime submitTime;
    private LocalDateTime finishTime;
    @TableLogic
    private Integer isDeleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}