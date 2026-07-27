package com.iris.agent.tools;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.concurrent.ConcurrentHashMap;

/** OCR/text cache for recognizeDocument (performance only — not a loop breaker). */
@Component
public class DocumentRecognizeGuard {

    private static final long CACHE_TTL_MS = 30 * 60 * 1000L;

    private final ConcurrentHashMap<Long, CachedText> contentByFileId = new ConcurrentHashMap<>();

    public void beginTurn(String memoryId) {
        // no-op: turn counters removed; root fix is Redis tool-message round-trip
    }

    public void endTurn(String memoryId) {
        // no-op
    }

    public String getCached(Long fileId) {
        if (fileId == null) {
            return null;
        }
        CachedText cached = contentByFileId.get(fileId);
        if (cached == null) {
            return null;
        }
        if (System.currentTimeMillis() - cached.atMs > CACHE_TTL_MS) {
            contentByFileId.remove(fileId, cached);
            return null;
        }
        return cached.text;
    }

    public void putCached(Long fileId, String text) {
        if (fileId == null || !StringUtils.hasText(text)) {
            return;
        }
        contentByFileId.put(fileId, new CachedText(text, System.currentTimeMillis()));
    }

    private record CachedText(String text, long atMs) {
    }
}