package com.iris.agent.rag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Case-based RAG retrieval over Redis-stored approved document chunks (in-app cosine).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentCaseRetriever {
    private final DocCaseIndexProperties properties;
    private final DocumentCaseEmbeddingSupport embeddingSupport;
    private final RedisDocumentCaseStore caseStore;

    public List<DocumentCaseHit> topK(String queryText, String docType, Long excludeDocumentId) {
        if (!properties.isRetrieveEnabled() || !embeddingSupport.isAvailable()) {
            return List.of();
        }
        if (!StringUtils.hasText(queryText)) {
            return List.of();
        }
        String query = truncate(queryText.trim(), properties.getRetrieveQueryChars());
        float[] queryVec;
        try {
            queryVec = embeddingSupport.embedOne(query);
        } catch (Exception ex) {
            log.warn("case retrieve embed failed: {}", ex.toString());
            return List.of();
        }
        if (queryVec == null || queryVec.length == 0) {
            return List.of();
        }

        List<DocumentCaseChunkRecord> candidates = caseStore.listAllChunks();
        if (candidates.isEmpty()) {
            return List.of();
        }

        String typeFilter = normalizeType(docType);
        int topK = Math.max(1, properties.getRetrieveTopK());
        double minScore = properties.getRetrieveMinScore();

        // Best chunk per document.
        Map<Long, DocumentCaseHit> bestByDoc = new LinkedHashMap<>();
        for (DocumentCaseChunkRecord chunk : candidates) {
            if (chunk == null || chunk.getDocumentId() == null || chunk.getEmbedding() == null) {
                continue;
            }
            if (excludeDocumentId != null && excludeDocumentId.equals(chunk.getDocumentId())) {
                continue;
            }
            if (typeFilter != null) {
                String chunkType = normalizeType(chunk.getDocType());
                if (chunkType != null && !typeFilter.equals(chunkType)) {
                    continue;
                }
            }
            double score = cosine(queryVec, chunk.getEmbedding());
            if (score < minScore) {
                continue;
            }
            DocumentCaseHit existing = bestByDoc.get(chunk.getDocumentId());
            if (existing == null || score > existing.getScore()) {
                bestByDoc.put(chunk.getDocumentId(), DocumentCaseHit.builder()
                        .documentId(chunk.getDocumentId())
                        .title(chunk.getTitle())
                        .docType(chunk.getDocType())
                        .chunkIdx(chunk.getChunkIdx())
                        .text(chunk.getText())
                        .score(score)
                        .build());
            }
        }

        List<DocumentCaseHit> hits = new ArrayList<>(bestByDoc.values());
        hits.sort(Comparator.comparingDouble(DocumentCaseHit::getScore).reversed());
        if (hits.size() > topK) {
            hits = hits.subList(0, topK);
        }
        log.info("case retrieve done, queryChars={}, candidates={}, hits={}, docType={}",
                query.length(), candidates.size(), hits.size(), docType);
        return List.copyOf(hits);
    }

    /** Build Chinese reference block for end-review prompt; empty if no hits. */
    public String formatForPrompt(List<DocumentCaseHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return "";
        }
        int snippetChars = Math.max(80, properties.getRetrieveSnippetChars());
        StringBuilder sb = new StringBuilder();
        sb.append("【相似已通过案例（仅供参照，不是强制标准；与当前规则/本文档冲突时，以当前规则与本文档为准）】\n");
        int i = 1;
        for (DocumentCaseHit hit : hits) {
            String title = StringUtils.hasText(hit.getTitle()) ? hit.getTitle().trim() : "(无标题)";
            String type = StringUtils.hasText(hit.getDocType()) ? hit.getDocType().trim() : "-";
            String snippet = truncate(hit.getText() == null ? "" : hit.getText().trim(), snippetChars);
            sb.append(i++)
                    .append(". 标题=")
                    .append(title)
                    .append(" 类型=")
                    .append(type)
                    .append(" 相似度=")
                    .append(String.format(Locale.ROOT, "%.3f", hit.getScore()))
                    .append("\n摘要：")
                    .append(snippet)
                    .append("\n");
        }
        return sb.toString().trim();
    }

    static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return -1d;
        }
        double dot = 0d;
        double na = 0d;
        double nb = 0d;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            na += (double) a[i] * a[i];
            nb += (double) b[i] * b[i];
        }
        if (na == 0d || nb == 0d) {
            return -1d;
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static String normalizeType(String docType) {
        if (!StringUtils.hasText(docType)) {
            return null;
        }
        return docType.trim().toUpperCase(Locale.ROOT);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (max <= 0 || text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }
}