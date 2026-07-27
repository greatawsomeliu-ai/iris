package com.iris.api.msg.mq;

import lombok.Data;

@Data
public class NotifyMqMessage {
    private String channel;
    private String scene;
    private Long userId;
    private String username;
    private String bizNo;
    private String bizTitle;
    private String operatorName;
    private String comment;
}
