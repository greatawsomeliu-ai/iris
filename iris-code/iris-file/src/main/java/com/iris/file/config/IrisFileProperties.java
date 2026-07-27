package com.iris.file.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Data
@ConfigurationProperties(prefix = "iris.file")
public class IrisFileProperties {
    /** Max upload size in bytes. Default 50MB. */
    private long maxFileSize = 50L * 1024 * 1024;

    /** Allowed extensions from Nacos, e.g. .pdf or pdf. */
    private List<String> allowedExtensions = new ArrayList<>(List.of(
            ".pdf", ".doc", ".docx", ".wps", ".xls", ".xlsx",
            ".ppt", ".pptx", ".png", ".jpg", ".jpeg", ".webp", ".bmp", ".txt", ".md"
    ));

    public Set<String> normalizedAllowedExtensions() {
        return allowedExtensions.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(this::normalizeExtension)
                .collect(Collectors.toSet());
    }

    public String normalizeExtension(String extension) {
        String value = extension.trim().toLowerCase(Locale.ROOT);
        return value.startsWith(".") ? value : "." + value;
    }
}