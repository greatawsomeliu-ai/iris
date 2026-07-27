package com.iris.api.document.mq;

import lombok.Data;

/**
 * 文档提交审核后投递到 MQ 的消息体。
 */
@Data
public class DocumentReviewMqMessage {
    private Long documentId;
    private Long fileId;
    private Long reviewId;
    /** 库中登记标题，供 AI 与正文一致性核对 */
    private String title;
    /** 库中登记类型：GENERAL / CONTRACT / REPORT */
    private String docType;
}
