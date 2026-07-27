package com.iris.framework.rabbitmq.support;

/**
 * 不可重试的业务失败：直接 ACK，不进入重试/死信。
 */
public class PermanentMqException extends RuntimeException {
    public PermanentMqException(String message) {
        super(message);
    }

    public PermanentMqException(String message, Throwable cause) {
        super(message, cause);
    }
}