package com.iris.document.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.document.enums.ReviewTaskStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_review_task")
public class DocReviewTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String reviewNo;
    private Long documentId;
    private ReviewTaskStatus status;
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