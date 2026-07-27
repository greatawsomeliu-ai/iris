package com.iris.framework.extract.config;

import com.iris.framework.extract.DocxDocumentContentExtractor;
import com.iris.framework.extract.DocumentContentExtractor;
import com.iris.framework.extract.DocumentExtractProperties;
import com.iris.framework.extract.FileContentDownloader;
import com.iris.framework.extract.ImageDocumentContentExtractor;
import com.iris.framework.extract.PdfDocumentContentExtractor;
import com.iris.framework.extract.TextDocumentContentExtractor;
import com.iris.framework.extract.ocr.OcrProperties;
import com.iris.framework.extract.ocr.OcrService;
import com.iris.framework.extract.ocr.TesseractOcrService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties({DocumentExtractProperties.class, OcrProperties.class})
public class ExtractAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public FileContentDownloader fileContentDownloader() {
        return new FileContentDownloader();
    }

    @Bean
    @ConditionalOnMissingBean
    public OcrService ocrService(OcrProperties properties) {
        return new TesseractOcrService(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public PdfDocumentContentExtractor pdfDocumentContentExtractor(
            DocumentExtractProperties properties,
            OcrService ocrService) {
        return new PdfDocumentContentExtractor(properties, ocrService);
    }

    @Bean
    @ConditionalOnMissingBean
    public TextDocumentContentExtractor textDocumentContentExtractor(DocumentExtractProperties properties) {
        return new TextDocumentContentExtractor(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public ImageDocumentContentExtractor imageDocumentContentExtractor(
            DocumentExtractProperties properties,
            OcrService ocrService) {
        return new ImageDocumentContentExtractor(properties, ocrService);
    }

    @Bean
    @ConditionalOnMissingBean
    public DocxDocumentContentExtractor docxDocumentContentExtractor(DocumentExtractProperties properties) {
        return new DocxDocumentContentExtractor(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public DocumentContentExtractor documentContentExtractor(
            PdfDocumentContentExtractor pdfDocumentContentExtractor,
            TextDocumentContentExtractor textDocumentContentExtractor,
            ImageDocumentContentExtractor imageDocumentContentExtractor,
            DocxDocumentContentExtractor docxDocumentContentExtractor) {
        return new DocumentContentExtractor(
                pdfDocumentContentExtractor,
                textDocumentContentExtractor,
                imageDocumentContentExtractor,
                docxDocumentContentExtractor);
    }
}
