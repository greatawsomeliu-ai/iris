package com.iris.agent.rag;

import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

final class DocumentCaseTextChunker {
    private DocumentCaseTextChunker() {
    }

    static List<String> chunk(String text, int chunkSize, int overlap, int minChunkChars) {
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        int size = Math.max(100, chunkSize);
        int ov = Math.max(0, Math.min(overlap, size / 2));
        int minChars = Math.max(1, minChunkChars);

        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.length() < minChars) {
            return List.of();
        }
        if (normalized.length() <= size) {
            return List.of(normalized);
        }

        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + size, normalized.length());
            // Prefer break at paragraph or sentence boundary when not last chunk.
            if (end < normalized.length()) {
                int breakAt = findBreak(normalized, start, end);
                if (breakAt > start + minChars) {
                    end = breakAt;
                }
            }
            String part = normalized.substring(start, end).trim();
            if (part.length() >= minChars) {
                chunks.add(part);
            }
            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(end - ov, start + 1);
        }
        return chunks;
    }

    private static int findBreak(String text, int start, int end) {
        int windowStart = Math.max(start + (end - start) / 2, start);
        for (int i = end; i > windowStart; i--) {
            char c = text.charAt(i - 1);
            if (c == '\n' || c == '。' || c == '！' || c == '？' || c == ';' || c == '；') {
                return i;
            }
        }
        return end;
    }
}