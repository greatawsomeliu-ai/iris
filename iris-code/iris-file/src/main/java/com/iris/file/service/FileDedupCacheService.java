package com.iris.file.service;

import com.iris.framework.cache.helper.CacheHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Optional;

/** Redis cache for same-user content-hash -> fileId (DB remains source of truth). */
@Service
@Slf4j
public class FileDedupCacheService {

    private static final String KEY_PREFIX = "iris:file:dedup:";
    private static final Duration TTL = Duration.ofDays(30);

    private final ObjectProvider<CacheHelper> cacheHelperProvider;

    public FileDedupCacheService(ObjectProvider<CacheHelper> cacheHelperProvider) {
        this.cacheHelperProvider = cacheHelperProvider;
    }

    public Optional<Long> getFileId(Long uploaderId, String contentHash) {
        CacheHelper cache = cacheHelperProvider.getIfAvailable();
        if (cache == null || uploaderId == null || !StringUtils.hasText(contentHash)) {
            return Optional.empty();
        }
        try {
            return cache.get(key(uploaderId, contentHash)).flatMap(this::parseLong);
        } catch (Exception e) {
            log.warn("read file dedup cache failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public void put(Long uploaderId, String contentHash, Long fileId) {
        CacheHelper cache = cacheHelperProvider.getIfAvailable();
        if (cache == null || uploaderId == null || !StringUtils.hasText(contentHash) || fileId == null) {
            return;
        }
        try {
            cache.set(key(uploaderId, contentHash), String.valueOf(fileId), TTL);
        } catch (Exception e) {
            log.warn("write file dedup cache failed: {}", e.getMessage());
        }
    }

    public void evict(Long uploaderId, String contentHash) {
        CacheHelper cache = cacheHelperProvider.getIfAvailable();
        if (cache == null || uploaderId == null || !StringUtils.hasText(contentHash)) {
            return;
        }
        try {
            cache.delete(key(uploaderId, contentHash));
        } catch (Exception e) {
            log.warn("evict file dedup cache failed: {}", e.getMessage());
        }
    }

    private static String key(Long uploaderId, String contentHash) {
        return KEY_PREFIX + uploaderId + ":" + contentHash.trim().toLowerCase();
    }

    private Optional<Long> parseLong(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(raw.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}