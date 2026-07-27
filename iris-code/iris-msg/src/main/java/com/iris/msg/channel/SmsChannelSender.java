package com.iris.msg.channel;

import com.iris.api.msg.NotifyChannels;
import com.iris.api.msg.mq.NotifyMqMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SmsChannelSender implements MsgChannelSender {
    @Override
    public boolean supports(String channel) {
        return NotifyChannels.SMS.equalsIgnoreCase(channel);
    }

    @Override
    public void send(NotifyMqMessage message, String phone) {
        log.warn("SMS channel not implemented yet, scene={}, phone={}, bizNo={}",
                message.getScene(), phone, message.getBizNo());
    }
}
