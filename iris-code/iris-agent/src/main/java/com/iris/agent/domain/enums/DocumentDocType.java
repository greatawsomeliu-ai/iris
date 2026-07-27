package com.iris.agent.domain.enums;

import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Document type for create/update tools. Code is stored in DB; label is user-facing Chinese.
 */
public enum DocumentDocType {
    GENERAL("\u901a\u7528"),
    CONTRACT("\u5408\u540c"),
    REPORT("\u62a5\u544a");

    private final String label;

    DocumentDocType(String label) {
        this.label = label;
    }

    public String getCode() {
        return name();
    }

    public String getLabel() {
        return label;
    }

    public static DocumentDocType defaultType() {
        return GENERAL;
    }

    /** Resolve from English code or Chinese label; blank -> GENERAL. */
    public static DocumentDocType fromUserInput(String raw) {
        if (!StringUtils.hasText(raw)) {
            return defaultType();
        }
        String t = raw.trim();
        for (DocumentDocType type : values()) {
            if (type.name().equalsIgnoreCase(t) || type.label.equals(t)) {
                return type;
            }
        }
        String lower = t.toLowerCase(Locale.ROOT);
        for (DocumentDocType type : values()) {
            if (type.name().toLowerCase(Locale.ROOT).equals(lower)) {
                return type;
            }
        }
        return defaultType();
    }

    public static Optional<DocumentDocType> tryParse(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Optional.empty();
        }
        String t = raw.trim();
        for (DocumentDocType type : values()) {
            if (type.name().equalsIgnoreCase(t) || type.label.equals(t)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    /** e.g. GENERAL=\u901a\u7528, CONTRACT=\u5408\u540c, REPORT=\u62a5\u544a */
    public static String describeForPrompt() {
        return Arrays.stream(values())
                .map(t -> t.name() + "=" + t.label)
                .collect(Collectors.joining(", "));
    }

    /** User-facing list: \u901a\u7528 / \u5408\u540c / \u62a5\u544a */
    public static String labelsForUser() {
        return Arrays.stream(values())
                .map(DocumentDocType::getLabel)
                .collect(Collectors.joining("\u3001"));
    }

    /** Replace English codes in assistant text with Chinese labels. */
    public static String localizeCodes(String text) {
        if (!StringUtils.hasText(text)) {
            return text == null ? "" : text;
        }
        String out = text;
        for (DocumentDocType type : values()) {
            out = out.replaceAll("(?i)\\b" + type.name() + "\\b", type.label);
        }
        return out;
    }
}