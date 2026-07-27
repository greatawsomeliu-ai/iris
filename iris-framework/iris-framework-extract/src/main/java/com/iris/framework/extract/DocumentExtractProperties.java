package com.iris.framework.extract;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.extract")
public class DocumentExtractProperties {
    /** 少于此字数视为「几乎无正文」 */
    private int minTextChars = 80;
    /** 小于该宽高的图视为装饰图，跳过 OCR */
    private int minImageWidth = 80;
    private int minImageHeight = 80;
    /** 扫描件渲染 DPI */
    private int scanRenderDpi = 150;
    /** 喂给模型的最大字符数（超出截断） */
    private int maxPromptChars = 20000;
}
