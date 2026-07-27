package com.iris.framework.minio.service;

import com.iris.framework.minio.model.MinioUploadResult;
import com.iris.framework.minio.properties.MinIOProperties;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
public class MinioServer {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final MinioClient minioClient;
    private final MinIOProperties properties;

    public MinioUploadResult upload(InputStream inputStream,
                                    long size,
                                    String contentType,
                                    String originalFilename,
                                    String routePrefix) throws Exception {
        String objectKey = buildObjectKey(originalFilename, routePrefix);
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(properties.getBucketName())
                .object(objectKey)
                .stream(inputStream, size, -1)
                .contentType(StringUtils.hasText(contentType) ? contentType : "application/octet-stream")
                .build());
        return new MinioUploadResult(objectKey, getAccessUrl(objectKey));
    }

    /**
     * 公开读：返回可直接访问的永久 URL；否则返回预签名 URL。
     */
    public String getAccessUrl(String objectKey) throws Exception {
        if (properties.isPublicRead()) {
            return buildPublicUrl(objectKey);
        }
        return getPresignedUrl(objectKey);
    }

    public String getPresignedUrl(String objectKey) throws Exception {
        return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                .method(Method.GET)
                .bucket(properties.getBucketName())
                .object(objectKey)
                .expiry(properties.getPresignedUrlExpireMinutes(), TimeUnit.MINUTES)
                .build());
    }

    public void deleteObject(String objectKey) throws Exception {
        minioClient.removeObject(RemoveObjectArgs.builder()
                .bucket(properties.getBucketName())
                .object(objectKey)
                .build());
    }

    private String buildPublicUrl(String objectKey) {
        String base = StringUtils.hasText(properties.getPublicBaseUrl())
                ? properties.getPublicBaseUrl().trim()
                : properties.getEndpoint().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String key = objectKey.startsWith("/") ? objectKey.substring(1) : objectKey;
        return base + "/" + properties.getBucketName() + "/" + key;
    }

    private String buildObjectKey(String originalFilename, String routePrefix) {
        String suffix = extractSuffix(originalFilename);
        String normalizedPrefix = normalizePrefix(routePrefix);
        return normalizedPrefix + LocalDate.now().format(DATE_FORMAT) + "/" + UUID.randomUUID() + suffix;
    }

    private String normalizePrefix(String routePrefix) {
        if (!StringUtils.hasText(routePrefix)) {
            return "files/";
        }
        String prefix = routePrefix.trim().replace('\\', '/');
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        return prefix.endsWith("/") ? prefix : prefix + "/";
    }

    private String extractSuffix(String originalFilename) {
        if (!StringUtils.hasText(originalFilename) || !originalFilename.contains(".")) {
            return "";
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.'));
    }
}
