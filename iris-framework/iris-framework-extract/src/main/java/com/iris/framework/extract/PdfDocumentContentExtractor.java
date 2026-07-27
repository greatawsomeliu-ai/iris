package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import com.iris.framework.extract.ocr.OcrService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.pdf.PDFParser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.util.StringUtils;
import org.xml.sax.ContentHandler;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 仅处理 PDF：Tika 抽正文 + 形态判断 +（可选）OCR。
 */
@Slf4j
@RequiredArgsConstructor
public class PdfDocumentContentExtractor {
    private final DocumentExtractProperties properties;
    private final OcrService ocrService;

    public boolean supports(byte[] content) {
        return content != null
                && content.length >= 4
                && content[0] == '%'
                && content[1] == 'P'
                && content[2] == 'D'
                && content[3] == 'F';
    }

    public ExtractedDocument extract(byte[] pdfBytes) {
        if (!supports(pdfBytes)) {
            throw new BizException("当前仅支持 PDF 文档审核");
        }
        String bodyText = extractTextByTika(pdfBytes);
        int textChars = countMeaningfulChars(bodyText);
        List<BufferedImage> embeddedImages = extractEmbeddedImages(pdfBytes);
        DocumentStructureType structure = classify(textChars, embeddedImages.size());
        log.info("pdf structure={}, textChars={}, embeddedImages={}, ocrEnabled={}",
                structure, textChars, embeddedImages.size(), ocrService.isEnabled());

        List<String> ocrTexts = new ArrayList<>();
        if (structure == DocumentStructureType.SCAN) {
            ocrTexts.addAll(ocrRenderedPages(pdfBytes));
        } else if (structure == DocumentStructureType.MIXED) {
            ocrTexts.addAll(ocrImages(embeddedImages));
        }

        ExtractedDocument doc = ExtractedDocument.builder()
                .structureType(structure)
                .bodyText(truncate(bodyText))
                .imageOcrTexts(ocrTexts)
                .build();
        String prompt = doc.toPromptText();
        if (!StringUtils.hasText(prompt)) {
            throw new BizException("未能从 PDF 中提取到可用文本，请检查是否为扫描件并启用 OCR");
        }
        if (prompt.length() > properties.getMaxPromptChars()) {
            doc.setBodyText(truncate(prompt));
            doc.setImageOcrTexts(List.of());
        }
        return doc;
    }

    private DocumentStructureType classify(int textChars, int imageCount) {
        boolean hasText = textChars >= properties.getMinTextChars();
        boolean hasImage = imageCount > 0;
        if (!hasText && hasImage) {
            return DocumentStructureType.SCAN;
        }
        if (hasText && hasImage) {
            return DocumentStructureType.MIXED;
        }
        if (!hasText) {
            return DocumentStructureType.SCAN;
        }
        return DocumentStructureType.TEXT;
    }

    private String extractTextByTika(byte[] pdfBytes) {
        try {
            ContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();
            new PDFParser().parse(new ByteArrayInputStream(pdfBytes), handler, metadata, context);
            return handler.toString() == null ? "" : handler.toString();
        } catch (Exception ex) {
            log.error("tika extract pdf text failed", ex);
            throw new BizException("PDF 文本抽取失败");
        }
    }

    private List<BufferedImage> extractEmbeddedImages(byte[] pdfBytes) {
        List<BufferedImage> images = new ArrayList<>();
        try (PDDocument document = PDDocument.load(pdfBytes)) {
            for (PDPage page : document.getPages()) {
                PDResources resources = page.getResources();
                if (resources == null) {
                    continue;
                }
                for (var name : resources.getXObjectNames()) {
                    PDXObject xObject = resources.getXObject(name);
                    if (!(xObject instanceof PDImageXObject image)) {
                        continue;
                    }
                    if (image.getWidth() < properties.getMinImageWidth()
                            || image.getHeight() < properties.getMinImageHeight()) {
                        continue;
                    }
                    images.add(image.getImage());
                }
            }
        } catch (Exception ex) {
            log.warn("extract embedded pdf images failed: {}", ex.getMessage());
        }
        return images;
    }

    private List<String> ocrRenderedPages(byte[] pdfBytes) {
        if (!ocrService.isEnabled()) {
            log.warn("scan pdf detected but OCR disabled");
            return List.of();
        }
        List<String> texts = new ArrayList<>();
        try (PDDocument document = PDDocument.load(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(document);
            int pages = document.getNumberOfPages();
            for (int i = 0; i < pages; i++) {
                BufferedImage image = renderer.renderImageWithDPI(i, properties.getScanRenderDpi());
                String text = ocrService.recognize(image);
                if (StringUtils.hasText(text)) {
                    texts.add(text);
                }
            }
        } catch (Exception ex) {
            log.warn("render/ocr pdf pages failed: {}", ex.getMessage());
        }
        return texts;
    }

    private List<String> ocrImages(List<BufferedImage> images) {
        if (!ocrService.isEnabled() || images.isEmpty()) {
            if (!images.isEmpty() && !ocrService.isEnabled()) {
                log.warn("mixed pdf has {} images but OCR disabled", images.size());
            }
            return List.of();
        }
        List<String> texts = new ArrayList<>();
        for (BufferedImage image : images) {
            String text = ocrService.recognize(image);
            if (StringUtils.hasText(text)) {
                texts.add(text);
            }
        }
        return texts;
    }

    private int countMeaningfulChars(String text) {
        if (!StringUtils.hasText(text)) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isWhitespace(c)) {
                count++;
            }
        }
        return count;
    }

    private String truncate(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String trimmed = text.trim();
        int max = properties.getMaxPromptChars();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max);
    }
}
