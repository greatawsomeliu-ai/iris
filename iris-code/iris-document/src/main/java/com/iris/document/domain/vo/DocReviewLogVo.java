package com.iris.document.domain.vo;

import com.iris.document.enums.ReviewAction;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocReviewLogVo {
    private Long id;
    private Long reviewId;
    private Long documentId;
    private ReviewAction action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private LocalDateTime createTime;
}