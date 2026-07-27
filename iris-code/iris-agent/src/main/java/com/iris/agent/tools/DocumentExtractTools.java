package com.iris.agent.tools;

import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.extract.DocumentContentExtractor;
import com.iris.framework.extract.ExtractedDocument;
import com.iris.framework.extract.FileContentDownloader;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Chat-facing document recognition (PDF / text / image OCR / DOCX).
 * Tool output is for the model only.
 */
@Component("documentExtractTools")
@RequiredArgsConstructor
@Slf4j
public class DocumentExtractTools {

    private static final int MAX_BATCH = 10;

    private final FileFeignClient fileFeignClient;
    private final FileContentDownloader fileContentDownloader;
    private final DocumentContentExtractor documentContentExtractor;
    private final DocumentRecognizeGuard recognizeGuard;

    @Tool("""
            识别并提取已上传文档的正文内容（支持 PDF、TXT、MD、图片 OCR、DOCX）。
            参数 fileId 为用户上传文件的 ID。
            当用户要求 IRIS 文档预审、摘要、阅读或基于文件内容问答时调用。
            若本轮有多个附件需要解读：优先调用 recognizeDocuments(fileIdsCsv)，或对本轮每个 fileId 各调用一次本工具。
            每个 fileId 本轮最多识别一次；全部所需文件识别完成后再给出综合中文回复，不要只读完第一个就结束。
            返回的是给模型用的原文，不要把全文原样贴进对用户的回复。
            """)
    public String recognizeDocument(Long fileId) {
        return recognizeOne(fileId);
    }

    @Tool("""
            批量识别多个已上传文档的正文（支持 PDF、TXT、MD、图片 OCR、DOCX）。
            参数 fileIdsCsv：逗号分隔的 fileId 列表（例如 "12,15,18"）。
            当本轮消息含多个 fileId= / [session-file]，或用户要求一并解读/对比/汇总多个附件时调用本工具（一次即可）。
            每个 fileId 最多识别一次；全部完成后综合回答，不要漏读任何一个指定文件。
            返回按文件分段的原文，供模型归纳；不要把全文原样贴给用户。
            """)
    public String recognizeDocuments(String fileIdsCsv) {
        List<Long> ids = parseFileIds(fileIdsCsv);
        if (ids.isEmpty()) {
            return "ERROR: fileIdsCsv 无效或为空";
        }
        if (ids.size() > MAX_BATCH) {
            ids = ids.subList(0, MAX_BATCH);
        }
        StringBuilder out = new StringBuilder();
        out.append("共识别 ").append(ids.size()).append(" 个文件：\n");
        for (int i = 0; i < ids.size(); i++) {
            Long fileId = ids.get(i);
            out.append("\n======== 文件 ").append(i + 1).append(" / fileId=").append(fileId).append(" ========\n");
            out.append(recognizeOne(fileId)).append('\n');
        }
        return out.toString().trim();
    }

    private String recognizeOne(Long fileId) {
        if (fileId == null || fileId <= 0) {
            return "ERROR: fileId 无效";
        }
        String cached = recognizeGuard.getCached(fileId);
        if (StringUtils.hasText(cached)) {
            log.info("recognizeDocument cache hit fileId={} chars={}", fileId, cached.length());
            return cached;
        }
        try {
            String accessUrl = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(fileId));
            if (!StringUtils.hasText(accessUrl)) {
                return "ERROR: 无法获取文件访问地址";
            }
            ExtractedDocument extracted = documentContentExtractor.extractFromUrl(
                    fileContentDownloader, accessUrl, fileId);
            String promptText = extracted.toPromptText();
            log.info("recognizeDocument fileId={}, structure={}, chars={}",
                    fileId, extracted.getStructureType(),
                    promptText == null ? 0 : promptText.length());
            if (!StringUtils.hasText(promptText)) {
                return "ERROR: 未能从文档中提取到有效文本";
            }
            recognizeGuard.putCached(fileId, promptText);
            return promptText;
        } catch (BizException e) {
            log.warn("recognizeDocument biz failed, fileId={}: {}", fileId, e.getMessage());
            return "ERROR: " + e.getMessage();
        } catch (Exception e) {
            log.error("recognizeDocument failed, fileId={}", fileId, e);
            return "ERROR: 文档识别失败，请稍后重试";
        }
    }

    static List<Long> parseFileIds(String csv) {
        if (!StringUtils.hasText(csv)) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String part : csv.split("[,，\\s]+")) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            try {
                long id = Long.parseLong(part.trim());
                if (id > 0) {
                    ids.add(id);
                }
            } catch (NumberFormatException ignored) {
                // skip invalid token
            }
        }
        return new ArrayList<>(ids);
    }
}
