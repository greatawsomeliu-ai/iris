package com.iris.agent.domain.enums;

import org.springframework.util.StringUtils;

/**
 * Chat routing intents for the multi-agent assistant.
 */
public enum AgentIntent {
    /** Document create/update/submit/review operations via tools. */
    DOCUMENT,
    /** Ticket create/submit/query/cancel via tools. */
    TICKET,
    /** General Q&A / how-to / chitchat without write tools. */
    QA;

    public static AgentIntent fromRaw(String raw) {
        if (!StringUtils.hasText(raw)) {
            return QA;
        }
        String trimmed = raw.trim();
        String t = trimmed.toUpperCase();
        if (t.contains("TICKET") || trimmed.contains("\u5de5\u5355")) {
            return TICKET;
        }
        if (t.contains("DOCUMENT") || t.contains("DOC") || "\u6587\u6863".equals(trimmed)) {
            return DOCUMENT;
        }
        return QA;
    }
}