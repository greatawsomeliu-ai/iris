package com.iris.api.document.mq;

import lombok.Data;

/**
 * 文档审核通过归档后，投递到 MQ 触发案例向量索引（Case-based RAG）。
 */
@Data
public class DocumentCaseIndexMqMessage {
    private Long documentId;
    private Long fileId;
    private String title;
    /** GENERAL / CONTRACT / REPORT */
    private String docType;
    private Long ownerId;
    private String ownerName;
}