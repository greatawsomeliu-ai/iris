package com.iris.document.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.document.enums.ReviewAction;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_review_log")
public class DocReviewLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reviewId;
    private Long documentId;
    private ReviewAction action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private LocalDateTime createTime;
}