package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;

/**
 * DOCX text extraction via Apache POI.
 */
@Slf4j
@RequiredArgsConstructor
public class DocxDocumentContentExtractor {
    private final DocumentExtractProperties properties;

    public boolean supports(byte[] content, String fileName) {
        if (content == null || content.length == 0) {
            return false;
        }
        if (ExtractSupport.hasExtension(fileName, ".docx")) {
            return true;
        }
        // OOXML packages are ZIP; without extension we do not claim (xlsx/pptx collide).
        return false;
    }

    public ExtractedDocument extract(byte[] content, String fileName) {
        if (!supports(content, fileName)) {
            throw new BizException("当前文件不是 DOCX 文档");
        }
        if (!ExtractSupport.isZipMagic(content)) {
            throw new BizException("DOCX 文件损坏或格式不正确");
        }
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            String body = extractor.getText();
            body = ExtractSupport.truncate(body, properties.getMaxPromptChars());
            if (!StringUtils.hasText(body)) {
                throw new BizException("未能从 DOCX 中提取到可用文本");
            }
            log.info("docx extracted, fileName={}, chars={}", fileName, body.length());
            return ExtractedDocument.builder()
                    .structureType(DocumentStructureType.TEXT)
                    .bodyText(body)
                    .build();
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("docx extract failed, fileName={}", fileName, ex);
            throw new BizException("DOCX 文本抽取失败");
        }
    }
}
