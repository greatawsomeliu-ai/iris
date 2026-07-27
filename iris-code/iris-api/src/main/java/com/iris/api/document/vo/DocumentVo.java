package com.iris.api.document.vo;

import lombok.Data;

@Data
public class DocumentVo {
    private Long id;
    private String docNo;
    private String title;
    private Long fileId;
    private String docType;
    private String status;
    private Long ownerId;
    private String ownerName;
    private Long currentReviewId;
    private String createTime;
    private String updateTime;
}
