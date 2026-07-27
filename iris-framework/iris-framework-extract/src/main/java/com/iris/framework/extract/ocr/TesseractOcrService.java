package com.iris.framework.extract.ocr;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.ITessAPI.TessOcrEngineMode;
import net.sourceforge.tess4j.ITessAPI.TessPageSegMode;
import org.springframework.util.StringUtils;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

@Slf4j
@RequiredArgsConstructor
public class TesseractOcrService implements OcrService {
    private final OcrProperties properties;
    private ITesseract tesseract;

    @PostConstruct
    public void init() {
        if (!properties.isEnabled()) {
            log.info("OCR disabled (iris.ocr.enabled=false)");
            return;
        }
        try {
            Tesseract engine = new Tesseract();
            if (StringUtils.hasText(properties.getDataPath())) {
                engine.setDatapath(properties.getDataPath());
            }
            engine.setLanguage(properties.getLanguage());
            // 仅用 LSTM，减少自适应词典刷屏 "No best words!!"
            engine.setOcrEngineMode(TessOcrEngineMode.OEM_LSTM_ONLY);
            engine.setPageSegMode(TessPageSegMode.PSM_AUTO);
            this.tesseract = engine;
            log.info("OCR enabled, language={}, oem=LSTM_ONLY", properties.getLanguage());
        } catch (Exception ex) {
            log.warn("OCR init failed, will skip image recognition: {}", ex.getMessage());
            this.tesseract = null;
        }
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled() && tesseract != null;
    }

    @Override
    public String recognize(BufferedImage image) {
        if (!isEnabled() || image == null) {
            return "";
        }
        PrintStream originalErr = System.err;
        try {
            // Tesseract 原生告警打在 stderr，避免控制台被 No best words!! 刷屏
            System.setErr(new PrintStream(new ByteArrayOutputStream()));
            String text = tesseract.doOCR(image);
            return text == null ? "" : text.trim();
        } catch (Exception ex) {
            log.warn("OCR recognize failed: {}", ex.getMessage());
            return "";
        } finally {
            System.setErr(originalErr);
        }
    }
}
