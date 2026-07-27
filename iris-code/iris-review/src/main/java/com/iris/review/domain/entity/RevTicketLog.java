package com.iris.review.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.review.enums.TicketReviewAction;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rev_ticket_log")
public class RevTicketLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reviewId;
    private Long ticketId;
    private TicketReviewAction action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private LocalDateTime createTime;
}