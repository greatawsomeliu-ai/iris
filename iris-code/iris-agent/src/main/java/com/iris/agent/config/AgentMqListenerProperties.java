package com.iris.agent.config;

import com.iris.framework.rabbitmq.support.MqListenerTune;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.rabbitmq.listener")
public class AgentMqListenerProperties {
    private MqListenerTune documentReview = heavyAi();
    private MqListenerTune ticketReview = heavyAi();
    private MqListenerTune documentCaseIndex = heavyAi();
    private MqListenerTune dlq = lightDlq();

    private static MqListenerTune heavyAi() {
        MqListenerTune t = new MqListenerTune();
        t.setConcurrency(1);
        t.setMaxConcurrency(2);
        t.setPrefetch(1);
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