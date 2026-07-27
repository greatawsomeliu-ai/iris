package com.iris.file.util;

import com.iris.framework.common.exception.BizException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Content fingerprint for upload deduplication. */
public final class FileContentHasher {

    private FileContentHasher() {
    }

    public static String sha256Hex(byte[] bytes) {
        if (bytes == null) {
            throw new BizException("文件内容为空，无法计算摘要");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new BizException("无法计算文件摘要");
        }
    }
}