package com.iris.framework.extract;

import org.springframework.util.StringUtils;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Shared helpers for content-type sniffing and text normalization.
 */
public final class ExtractSupport {
    private ExtractSupport() {
    }

    public static String normalizeFileName(String fileName) {
        return fileName == null ? "" : fileName.trim().toLowerCase(Locale.ROOT);
    }

    public static String extensionOf(String fileName) {
        String name = normalizeFileName(fileName);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot);
    }

    public static boolean hasExtension(String fileName, String... extensions) {
        String ext = extensionOf(fileName);
        if (!StringUtils.hasText(ext)) {
            return false;
        }
        for (String candidate : extensions) {
            if (ext.equals(normalizeFileName(candidate))) {
                return true;
            }
        }
        return false;
    }

    /** Prefer original name; otherwise last path segment of access URL (keeps file suffix). */
    public static String resolveFileName(String preferredName, String accessUrl, Long fileId) {
        if (StringUtils.hasText(preferredName)) {
            return preferredName.trim();
        }
        if (StringUtils.hasText(accessUrl)) {
            String path = accessUrl;
            int q = path.indexOf('?');
            if (q >= 0) {
                path = path.substring(0, q);
            }
            int slash = path.lastIndexOf('/');
            if (slash >= 0 && slash < path.length() - 1) {
                String name = path.substring(slash + 1);
                if (StringUtils.hasText(name)) {
                    return name;
                }
            }
        }
        return fileId == null ? "unknown" : ("file-" + fileId);
    }

    public static boolean looksLikeText(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return false;
        }
        int sample = Math.min(bytes.length, 512);
        int printable = 0;
        for (int i = 0; i < sample; i++) {
            int b = bytes[i] & 0xff;
            if (b == 9 || b == 10 || b == 13 || (b >= 32 && b < 127) || b >= 0x80) {
                printable++;
            }
        }
        return (printable * 1.0 / sample) > 0.85;
    }

    public static Charset detectUtf8OrGbk(byte[] bytes) {
        String asUtf8 = new String(bytes, StandardCharsets.UTF_8);
        if (!asUtf8.contains("\uFFFD")) {
            return StandardCharsets.UTF_8;
        }
        return Charset.forName("GBK");
    }

    public static int countMeaningfulChars(String text) {
        if (!StringUtils.hasText(text)) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    public static String truncate(String text, int max) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max);
    }

    public static boolean isPdfMagic(byte[] content) {
        return content != null
                && content.length >= 4
                && content[0] == '%'
                && content[1] == 'P'
                && content[2] == 'D'
                && content[3] == 'F';
    }

    public static boolean isPngMagic(byte[] content) {
        return content != null
                && content.length >= 8
                && (content[0] & 0xff) == 0x89
                && content[1] == 0x50
                && content[2] == 0x4e
                && content[3] == 0x47;
    }

    public static boolean isJpegMagic(byte[] content) {
        return content != null
                && content.length >= 3
                && (content[0] & 0xff) == 0xff
                && (content[1] & 0xff) == 0xd8
                && (content[2] & 0xff) == 0xff;
    }

    public static boolean isBmpMagic(byte[] content) {
        return content != null
                && content.length >= 2
                && content[0] == 'B'
                && content[1] == 'M';
    }

    public static boolean isWebpMagic(byte[] content) {
        return content != null
                && content.length >= 12
                && content[0] == 'R'
                && content[1] == 'I'
                && content[2] == 'F'
                && content[3] == 'F'
                && content[8] == 'W'
                && content[9] == 'E'
                && content[10] == 'B'
                && content[11] == 'P';
    }

    public static boolean isZipMagic(byte[] content) {
        return content != null
                && content.length >= 4
                && content[0] == 'P'
                && content[1] == 'K'
                && (content[2] == 3 || content[2] == 5 || content[2] == 7)
                && (content[3] == 4 || content[3] == 6 || content[3] == 8);
    }
}
