package com.iris.msg.channel;

import com.iris.api.msg.mq.NotifyMqMessage;

public interface MsgChannelSender {
    boolean supports(String channel);
    void send(NotifyMqMessage message, String contact);
}
