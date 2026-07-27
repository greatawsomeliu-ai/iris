package com.iris.msg.config;

import com.iris.framework.rabbitmq.support.MqListenerTune;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.rabbitmq.listener")
public class MsgMqListenerProperties {
    private MqListenerTune notifyEmail = emailTune();
    private MqListenerTune dlq = lightDlq();

    private static MqListenerTune emailTune() {
        MqListenerTune t = new MqListenerTune();
        t.setConcurrency(2);
        t.setMaxConcurrency(5);
        t.setPrefetch(5);
        t.setDefaultRequeueRejected(false);
        return t;
    }

    private static MqListenerTune lightDlq() {
        MqListenerTune t = new MqListenerTune();
        t.setConcurrency(1);
        t.setMaxConcurrency(1);
        t.setPrefetch(1);
        t.setDefaultRequeueRejected(false);
        return t;
    }
}