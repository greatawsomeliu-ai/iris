package com.iris.framework.rabbitmq.support;

/** 命名容器工厂 bean 名，供 {@code @RabbitListener(containerFactory=...)} 引用。 */
public final class MqListenerFactoryNames {
    public static final String DOCUMENT_REVIEW = "documentReviewListenerFactory";
    public static final String TICKET_REVIEW = "ticketReviewListenerFactory";
    public static final String DOCUMENT_CASE_INDEX = "documentCaseIndexListenerFactory";
    public static final String NOTIFY_EMAIL = "notifyEmailListenerFactory";
    public static final String DLQ = "dlqListenerFactory";

    private MqListenerFactoryNames() {
    }
}