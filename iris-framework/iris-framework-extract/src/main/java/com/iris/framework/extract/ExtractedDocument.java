package com.iris.framework.extract;

import lombok.Builder;
import lombok.Data;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 从文件中抽取后、准备喂给大模型的内容。
 */
@Data
@Builder
public class ExtractedDocument {
    private DocumentStructureType structureType;
    private String bodyText;
    @Builder.Default
    private List<String> imageOcrTexts = new ArrayList<>();

    /**
     * 合并为模型输入文本：正文 + OCR 识别内容。
     */
    public String toPromptText() {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(bodyText)) {
            sb.append("【文档正文】\n").append(bodyText.trim()).append("\n");
        }
        List<String> ocrs = imageOcrTexts == null ? List.of() : imageOcrTexts.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
        if (!ocrs.isEmpty()) {
            if (!sb.isEmpty()) {
                sb.append("\n");
            }
            sb.append("【图片识别内容】\n");
            for (int i = 0; i < ocrs.size(); i++) {
                sb.append("图").append(i + 1).append(": ").append(ocrs.get(i)).append("\n");
            }
        }
        return sb.toString().trim();
    }
}
