package com.iris.framework.rabbitmq.support;

/**
 * 死信交换机与路由约定。业务队列通过 x-dead-letter-* 指向本 DLX。
 * 注意：已存在的无 DLX 参数队列无法原地修改，需使用 *.v2 新队列名或删队列重建。
 */
public final class MqDeadLetterConstants {
    public static final String DLX_EXCHANGE = "iris.dlx.exchange";

    public static final String DOCUMENT_REVIEW_DLQ_RK = "document.review.dlq";
    public static final String TICKET_REVIEW_DLQ_RK = "ticket.review.dlq";
    public static final String DOCUMENT_CASE_INDEX_DLQ_RK = "document.case.index.dlq";
    public static final String NOTIFY_EMAIL_DLQ_RK = "notify.email.dlq";

    public static final String DOCUMENT_REVIEW_DLQ = "iris.document.review.dlq";
    public static final String TICKET_REVIEW_DLQ = "iris.ticket.review.dlq";
    public static final String DOCUMENT_CASE_INDEX_DLQ = "iris.document.case.index.dlq";
    public static final String NOTIFY_EMAIL_DLQ = "iris.notify.email.dlq";

    private MqDeadLetterConstants() {
    }
}