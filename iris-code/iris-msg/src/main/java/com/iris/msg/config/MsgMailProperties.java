package com.iris.msg.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "iris.msg.mail")
public class MsgMailProperties {
    private boolean enabled = true;
    private String from;
    /** Fallback when scene has no template. */
    private String defaultSubject = "【IRIS】系统通知";
    private String defaultBody = "${bizTitle}";
    /**
     * scene -> template. Example key: TICKET_FINAL_APPROVED.
     * Placeholders: ${bizNo} ${bizTitle} ${operatorName} ${comment} ${scene} ${username}
     */
    private Map<String, Template> templates = new HashMap<>();

    @Data
    public static class Template {
        private String subject;
        private String body;
    }
}