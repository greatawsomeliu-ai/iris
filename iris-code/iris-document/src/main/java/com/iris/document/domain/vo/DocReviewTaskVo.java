package com.iris.document.domain.vo;

import com.iris.document.enums.ReviewTaskStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocReviewTaskVo {
    private Long id;
    private String reviewNo;
    private Long documentId;
    private String documentTitle;
    private Long fileId;
    private String docType;
    private ReviewTaskStatus status;
    private Long submitterId;
    private String submitterName;
    private Long reviewerId;
    private String reviewerName;
    private String comment;
    private LocalDateTime submitTime;
    private LocalDateTime finishTime;
}