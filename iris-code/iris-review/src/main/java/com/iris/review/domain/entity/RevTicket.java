package com.iris.review.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.review.enums.TicketStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("rev_ticket")
public class RevTicket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private String title;
    private String content;
    private String ticketType;
    private String priority;
    private TicketStatus status;
    /** 首个附件 ID，兼容旧字段 */
    private Long fileId;
    /** 附件 ID 列表，逗号分隔 */
    private String fileIds;
    private Long applicantId;
    private String applicantName;
    @TableLogic
    private Integer isDeleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}