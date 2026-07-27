package com.iris.agent.rag;

import com.iris.api.document.mq.DocumentCaseIndexMqMessage;
import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.extract.DocumentContentExtractor;
import com.iris.framework.extract.ExtractedDocument;
import com.iris.framework.extract.FileContentDownloader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentCaseIndexer {
    private final DocCaseIndexProperties properties;
    private final DocumentCaseEmbeddingSupport embeddingSupport;
    private final RedisDocumentCaseStore caseStore;
    private final FileFeignClient fileFeignClient;
    private final FileContentDownloader fileContentDownloader;
    private final DocumentContentExtractor documentContentExtractor;

    public void index(DocumentCaseIndexMqMessage message) {
        if (message == null || message.getDocumentId() == null || message.getFileId() == null) {
            log.warn("skip case index: incomplete message");
            return;
        }
        if (!properties.isEnabled()) {
            log.debug("skip case index: disabled, documentId={}", message.getDocumentId());
            return;
        }
        if (!embeddingSupport.isAvailable()) {
            log.warn("skip case index: embedding unavailable, documentId={}", message.getDocumentId());
            return;
        }

        try {
            String accessUrl = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(message.getFileId()));
            if (!StringUtils.hasText(accessUrl)) {
                throw new IllegalStateException("文件访问地址为空（远程文件服务降级）");
            }
            ExtractedDocument extracted = documentContentExtractor.extractFromUrl(
                    fileContentDownloader, accessUrl, message.getFileId());
            String promptText = extracted.toPromptText();
            List<String> chunks = DocumentCaseTextChunker.chunk(
                    promptText,
                    properties.getChunkSize(),
                    properties.getChunkOverlap(),
                    properties.getMinChunkChars());
            if (chunks.isEmpty()) {
                log.warn("skip case index: no usable text chunks, documentId={}", message.getDocumentId());
                caseStore.replaceDocumentChunks(message.getDocumentId(), List.of());
                return;
            }

            List<float[]> vectors = embeddingSupport.embedAll(chunks);
            if (vectors.size() != chunks.size()) {
                throw new IllegalStateException("embedding size mismatch, chunks="
                        + chunks.size() + ", vectors=" + vectors.size());
            }

            List<DocumentCaseChunkRecord> records = new ArrayList<>(chunks.size());
            for (int i = 0; i < chunks.size(); i++) {
                DocumentCaseChunkRecord record = new DocumentCaseChunkRecord();
                record.setDocumentId(message.getDocumentId());
                record.setFileId(message.getFileId());
                record.setTitle(StringUtils.hasText(message.getTitle()) ? message.getTitle().trim() : null);
                record.setDocType(message.getDocType());
                record.setOwnerId(message.getOwnerId());
                record.setOwnerName(message.getOwnerName());
                record.setChunkIdx(i);
                record.setText(chunks.get(i));
                record.setEmbedding(vectors.get(i));
                records.add(record);
            }
            caseStore.replaceDocumentChunks(message.getDocumentId(), records);
        } catch (Exception ex) {
            log.error("document case index failed, documentId={}, fileId={}",
                    message.getDocumentId(), message.getFileId(), ex);
            throw ex instanceof RuntimeException re ? re : new RuntimeException(ex);
        }
    }
}