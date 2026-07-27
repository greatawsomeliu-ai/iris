package com.iris.msg.support;

import com.iris.api.msg.mq.NotifyMqMessage;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Simple ${key} placeholder renderer for mail templates.
 */
public final class MailTemplateRenderer {
    private MailTemplateRenderer() {
    }

    public static String render(String template, NotifyMqMessage message) {
        if (!StringUtils.hasText(template)) {
            return "";
        }
        Map<String, String> vars = toVars(message);
        String result = template;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private static Map<String, String> toVars(NotifyMqMessage message) {
        Map<String, String> vars = new HashMap<>();
        vars.put("scene", safe(message == null ? null : message.getScene()));
        vars.put("userId", message == null || message.getUserId() == null ? "" : String.valueOf(message.getUserId()));
        vars.put("username", safe(message == null ? null : message.getUsername()));
        vars.put("bizNo", safe(message == null ? null : message.getBizNo()));
        vars.put("bizTitle", safe(message == null ? null : message.getBizTitle()));
        vars.put("operatorName", safe(message == null ? null : message.getOperatorName()));
        vars.put("comment", safe(message == null ? null : message.getComment()));
        return vars;
    }

    private static String safe(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }
}