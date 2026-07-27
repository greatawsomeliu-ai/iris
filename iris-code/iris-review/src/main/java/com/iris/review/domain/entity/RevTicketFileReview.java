package com.iris.review.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rev_ticket_file_review")
public class RevTicketFileReview {
    @TableId(type = IdType.AUTO)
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