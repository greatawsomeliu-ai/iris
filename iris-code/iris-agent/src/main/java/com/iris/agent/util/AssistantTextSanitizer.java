package com.iris.agent.util;

import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/**
 * Strip model-emitted tool-call markup / internal ids from user-visible assistant text.
 */
public final class AssistantTextSanitizer {

    private static final Pattern TOOL_CALL_BLOCK = Pattern.compile(
            "(?is)<\\s*tool_call\\b[^>]*>.*?</\\s*tool_call\\s*>"
    );
    private static final Pattern FUNCTION_BLOCK = Pattern.compile(
            "(?is)<\\s*function\\b[^>]*>.*?</\\s*function\\s*>"
    );
    private static final Pattern TOOL_REQUEST_BLOCK = Pattern.compile(
            "(?is)<\\s*tool_request\\b[^>]*>.*?</\\s*tool_request\\s*>"
    );
    private static final Pattern PARAMETER_TAG = Pattern.compile(
            "(?is)<\\s*/?\\s*parameter\\b[^>]*>"
    );
    private static final Pattern FILE_ID_INLINE = Pattern.compile(
            "(?i)[（(]\\s*fileId\\s*[=：:]\\s*\\d+\\s*[）)]|(?i)\\bfileId\\s*[=：:]\\s*\\d+"
    );
    private static final Pattern DOC_ID_INLINE = Pattern.compile(
            "(?i)[（(]\\s*documentId\\s*[=：:]\\s*\\d+\\s*[）)]|(?i)\\bdocumentId\\s*[=：:]\\s*\\d+"
    );
    private static final Pattern EMPTY_PARENS = Pattern.compile("[（(]\\s*[）)]");
    private static final Pattern FILLER_RUN = Pattern.compile(
            "(?s)((?:好的[，,]?)?(?:我先识别|让我先|我需要先了解)[^。！？\\n]{0,40}[。！？]?)\\s*\\1+"
    );

    private AssistantTextSanitizer() {
    }

    public static String sanitize(String text) {
        if (!StringUtils.hasText(text)) {
            return text == null ? "" : text;
        }
        String out = text;
        out = TOOL_CALL_BLOCK.matcher(out).replaceAll("");
        out = FUNCTION_BLOCK.matcher(out).replaceAll("");
        out = TOOL_REQUEST_BLOCK.matcher(out).replaceAll("");
        out = PARAMETER_TAG.matcher(out).replaceAll("");
        out = FILE_ID_INLINE.matcher(out).replaceAll("");
        out = DOC_ID_INLINE.matcher(out).replaceAll("");
        out = EMPTY_PARENS.matcher(out).replaceAll("");
        int dangling = indexOfIgnoreCase(out, "<tool_call");
        if (dangling >= 0) {
            out = out.substring(0, dangling);
        }
        dangling = indexOfIgnoreCase(out, "<function");
        if (dangling >= 0) {
            out = out.substring(0, dangling);
        }
        // Only collapse true repeated filler runs — never split on "." (breaks 1. 2. and .pdf).
        out = FILLER_RUN.matcher(out).replaceAll("$1");
        out = out.replaceAll("[ \\t]+\\n", "\n");
        out = out.replaceAll("\\n{3,}", "\n\n");
        out = out.replaceAll("[ \\t]{2,}", " ");
        return out.trim();
    }

    public static String sanitizeVisible(String text) {
        return sanitize(text);
    }

    public static final class StreamFilter {
        private final StringBuilder raw = new StringBuilder();
        private String lastClean = "";

        public String push(String token) {
            if (token == null || token.isEmpty()) {
                return "";
            }
            raw.append(token);
            return emitDelta();
        }

        public String finish() {
            return emitDelta();
        }

        public String fullClean() {
            return sanitizeVisible(raw.toString());
        }

        private String emitDelta() {
            String clean = lightSanitize(raw.toString());
            if (clean.startsWith(lastClean)) {
                String delta = clean.substring(lastClean.length());
                lastClean = clean;
                return delta;
            }
            lastClean = clean;
            return "";
        }

        private static String lightSanitize(String text) {
            if (!StringUtils.hasText(text)) {
                return "";
            }
            String out = text;
            out = TOOL_CALL_BLOCK.matcher(out).replaceAll("");
            out = FUNCTION_BLOCK.matcher(out).replaceAll("");
            out = TOOL_REQUEST_BLOCK.matcher(out).replaceAll("");
            int dangling = indexOfIgnoreCase(out, "<tool_call");
            if (dangling >= 0) {
                out = out.substring(0, dangling);
            }
            dangling = indexOfIgnoreCase(out, "<function");
            if (dangling >= 0) {
                out = out.substring(0, dangling);
            }
            return out;
        }
    }

    private static int indexOfIgnoreCase(String haystack, String needle) {
        return haystack.toLowerCase().indexOf(needle.toLowerCase());
    }
}