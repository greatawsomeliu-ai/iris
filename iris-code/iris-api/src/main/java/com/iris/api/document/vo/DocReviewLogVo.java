package com.iris.api.document.vo;

import lombok.Data;

@Data
public class DocReviewLogVo {
    private Long id;
    private Long reviewId;
    private Long documentId;
    private String action;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private String createTime;
}
