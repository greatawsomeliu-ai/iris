package com.iris.file.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FileUploadVo {
    private Long fileId;
    private String fileNo;
    private String originalName;
    private Long fileSize;
    private String contentType;
    private String objectKey;
    private String accessUrl;
    private LocalDateTime createTime;
    private Long uploaderId;
    private String uploaderName;
    /** true when this upload hit an existing same-user same-content record. */
    private Boolean reused;
}