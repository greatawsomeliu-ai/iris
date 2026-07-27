package com.iris.document.domain.vo;

import com.iris.document.enums.DocumentStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DocumentVo {
    private Long id;
    private String docNo;
    private String title;
    private Long fileId;
    private String docType;
    private DocumentStatus status;
    private Long ownerId;
    private String ownerName;
    private Long currentReviewId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}