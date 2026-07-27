package com.iris.agent.rag;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Stores document case chunks as Redis Hash JSON values (vanilla Redis, no Stack required).
 * Key: iris:doc:case:{documentId}, field: chunkIdx, set: iris:doc:case:ids
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisDocumentCaseStore {
    public static final String KEY_PREFIX = "iris:doc:case:";
    public static final String IDS_SET = "iris:doc:case:ids";

    private final StringRedisTemplate stringRedisTemplate;

    public void replaceDocumentChunks(Long documentId, List<DocumentCaseChunkRecord> chunks) {
        if (documentId == null) {
            return;
        }
        String key = KEY_PREFIX + documentId;
        stringRedisTemplate.delete(key);
        if (chunks == null || chunks.isEmpty()) {
            stringRedisTemplate.opsForSet().remove(IDS_SET, String.valueOf(documentId));
            log.info("document case index cleared (empty chunks), documentId={}", documentId);
            return;
        }
        Map<String, String> map = new HashMap<>(chunks.size());
        for (DocumentCaseChunkRecord chunk : chunks) {
            if (chunk == null) {
                continue;
            }
            map.put(String.valueOf(chunk.getChunkIdx()), JSONUtil.toJsonStr(chunk));
        }
        if (map.isEmpty()) {
            stringRedisTemplate.opsForSet().remove(IDS_SET, String.valueOf(documentId));
            return;
        }
        stringRedisTemplate.opsForHash().putAll(key, map);
        stringRedisTemplate.opsForSet().add(IDS_SET, String.valueOf(documentId));
        log.info("document case index saved, documentId={}, chunks={}", documentId, map.size());
    }

    /** Load all indexed chunks for in-app similarity search. */
    public List<DocumentCaseChunkRecord> listAllChunks() {
        Set<String> ids = stringRedisTemplate.opsForSet().members(IDS_SET);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<DocumentCaseChunkRecord> all = new ArrayList<>();
        for (String id : ids) {
            if (!StringUtils.hasText(id)) {
                continue;
            }
            Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(KEY_PREFIX + id.trim());
            if (entries == null || entries.isEmpty()) {
                continue;
            }
            for (Object raw : entries.values()) {
                if (raw == null) {
                    continue;
                }
                try {
                    DocumentCaseChunkRecord record = JSONUtil.toBean(String.valueOf(raw), DocumentCaseChunkRecord.class);
                    if (record != null && record.getEmbedding() != null && record.getEmbedding().length > 0) {
                        if (record.getDocumentId() == null) {
                            try {
                                record.setDocumentId(Long.parseLong(id.trim()));
                            } catch (NumberFormatException ignored) {
                                // keep null
                            }
                        }
                        all.add(record);
                    }
                } catch (Exception ex) {
                    log.warn("skip broken case chunk json, documentId={}", id);
                }
            }
        }
        return all;
    }
}