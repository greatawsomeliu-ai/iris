package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

/**
 * Plain-text extractors for .txt / .md (UTF-8 preferred, GBK fallback).
 */
@Slf4j
@RequiredArgsConstructor
public class TextDocumentContentExtractor {
    private final DocumentExtractProperties properties;

    public boolean supports(byte[] content, String fileName) {
        if (content == null || content.length == 0) {
            return false;
        }
        if (ExtractSupport.hasExtension(fileName, ".txt", ".md", ".markdown")) {
            return true;
        }
        // No extension (or unknown): only claim when clearly textual and not another binary format.
        if (ExtractSupport.isPdfMagic(content)
                || ExtractSupport.isPngMagic(content)
                || ExtractSupport.isJpegMagic(content)
                || ExtractSupport.isBmpMagic(content)
                || ExtractSupport.isWebpMagic(content)
                || ExtractSupport.isZipMagic(content)) {
            return false;
        }
        return ExtractSupport.looksLikeText(content);
    }

    public ExtractedDocument extract(byte[] content, String fileName) {
        if (!supports(content, fileName)) {
            throw new BizException("当前文件不是可识别的纯文本（txt/md）");
        }
        String body = new String(content, ExtractSupport.detectUtf8OrGbk(content));
        body = ExtractSupport.truncate(body, properties.getMaxPromptChars());
        if (!StringUtils.hasText(body)) {
            throw new BizException("未能从文本文件中提取到可用内容");
        }
        log.info("text extracted, fileName={}, chars={}", fileName, body.length());
        return ExtractedDocument.builder()
                .structureType(DocumentStructureType.TEXT)
                .bodyText(body)
                .build();
    }
}
