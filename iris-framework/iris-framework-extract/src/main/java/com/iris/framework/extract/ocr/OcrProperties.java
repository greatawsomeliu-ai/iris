package com.iris.framework.extract.ocr;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.ocr")
public class OcrProperties {
    /** 是否启用 OCR；未安装 Tesseract 时可先关掉 */
    private boolean enabled = false;
    /** 例如 chi_sim+eng */
    private String language = "chi_sim+eng";
    /** tessdata 目录；为空则走 TESSDATA_PREFIX / 默认路径 */
    private String dataPath;
}
