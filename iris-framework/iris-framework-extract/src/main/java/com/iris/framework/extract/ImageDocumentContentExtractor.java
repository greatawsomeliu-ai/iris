package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import com.iris.framework.extract.ocr.OcrService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;

/**
 * Standalone image OCR for png/jpg/jpeg/webp/bmp.
 */
@Slf4j
@RequiredArgsConstructor
public class ImageDocumentContentExtractor {
    private final DocumentExtractProperties properties;
    private final OcrService ocrService;

    public boolean supports(byte[] content, String fileName) {
        if (content == null || content.length == 0) {
            return false;
        }
        if (ExtractSupport.hasExtension(fileName, ".png", ".jpg", ".jpeg", ".webp", ".bmp")) {
            return true;
        }
        return ExtractSupport.isPngMagic(content)
                || ExtractSupport.isJpegMagic(content)
                || ExtractSupport.isBmpMagic(content)
                || ExtractSupport.isWebpMagic(content);
    }

    public ExtractedDocument extract(byte[] content, String fileName) {
        if (!supports(content, fileName)) {
            throw new BizException("当前文件不是可识别的图片");
        }
        if (!ocrService.isEnabled()) {
            throw new BizException("图片 OCR 未启用，请开启 iris.ocr.enabled 并配置 Tesseract");
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(content));
        } catch (Exception ex) {
            log.warn("decode image failed, fileName={}: {}", fileName, ex.getMessage());
            throw new BizException("无法解析图片文件");
        }
        if (image == null) {
            throw new BizException("无法解析图片（可能缺少 WebP 等解码器），请改用 PNG/JPG");
        }
        if (image.getWidth() < properties.getMinImageWidth()
                || image.getHeight() < properties.getMinImageHeight()) {
            throw new BizException("图片尺寸过小，无法进行 OCR");
        }
        String text = ocrService.recognize(image);
        text = ExtractSupport.truncate(text, properties.getMaxPromptChars());
        if (!StringUtils.hasText(text)) {
            throw new BizException("图片 OCR 未识别到有效文字");
        }
        log.info("image ocr done, fileName={}, chars={}", fileName, text.length());
        return ExtractedDocument.builder()
                .structureType(DocumentStructureType.SCAN)
                .imageOcrTexts(List.of(text))
                .build();
    }
}
