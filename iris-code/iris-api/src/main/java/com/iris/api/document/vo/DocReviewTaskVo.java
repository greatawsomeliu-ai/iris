package com.iris.api.document.vo;

import lombok.Data;

@Data
public class DocReviewTaskVo {
    private Long id;
    private String reviewNo;
    private Long documentId;
    private String documentTitle;
    private Long fileId;
    private String docType;
    private String status;
    private Long submitterId;
    private String submitterName;
    private Long reviewerId;
    private String reviewerName;
    private String comment;
    private String submitTime;
    private String finishTime;
}
