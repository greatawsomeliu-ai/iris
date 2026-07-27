package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Routes bytes (+ optional file name) to PDF / text / image / DOCX extractors.
 */
@Slf4j
@RequiredArgsConstructor
public class DocumentContentExtractor {
    private final PdfDocumentContentExtractor pdfDocumentContentExtractor;
    private final TextDocumentContentExtractor textDocumentContentExtractor;
    private final ImageDocumentContentExtractor imageDocumentContentExtractor;
    private final DocxDocumentContentExtractor docxDocumentContentExtractor;

    public boolean supports(byte[] content, String fileName) {
        return pdfDocumentContentExtractor.supports(content)
                || textDocumentContentExtractor.supports(content, fileName)
                || imageDocumentContentExtractor.supports(content, fileName)
                || docxDocumentContentExtractor.supports(content, fileName);
    }

    public ExtractedDocument extract(byte[] content, String fileName) {
        if (content == null || content.length == 0) {
            throw new BizException("文件内容为空");
        }
        if (pdfDocumentContentExtractor.supports(content)) {
            return pdfDocumentContentExtractor.extract(content);
        }
        if (docxDocumentContentExtractor.supports(content, fileName)) {
            return docxDocumentContentExtractor.extract(content, fileName);
        }
        if (imageDocumentContentExtractor.supports(content, fileName)) {
            return imageDocumentContentExtractor.extract(content, fileName);
        }
        if (textDocumentContentExtractor.supports(content, fileName)) {
            return textDocumentContentExtractor.extract(content, fileName);
        }
        throw new BizException("当前仅支持 PDF、TXT、MD、图片（PNG/JPG/WEBP/BMP）与 DOCX 的内容识别");
    }

    public ExtractedDocument extractFromUrl(FileContentDownloader downloader, String accessUrl, Long fileId) {
        byte[] bytes = downloader.download(accessUrl);
        String fileName = ExtractSupport.resolveFileName(null, accessUrl, fileId);
        ExtractedDocument extracted = extract(bytes, fileName);
        log.info("document extracted, fileName={}, structure={}",
                fileName, extracted.getStructureType());
        return extracted;
    }
}
