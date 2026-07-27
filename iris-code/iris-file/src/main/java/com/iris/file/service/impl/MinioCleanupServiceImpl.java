package com.iris.file.service.impl;

import com.iris.file.service.MinioCleanupService;
import com.iris.framework.minio.service.MinioServer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class MinioCleanupServiceImpl implements MinioCleanupService {
    private final MinioServer minioServer;

    @Override
    @Async
    public void deleteObjectAsync(String objectKey) {
        if (!StringUtils.hasText(objectKey)) {
            return;
        }
        try {
            minioServer.deleteObject(objectKey);
            log.info("async delete minio object ok, objectKey={}", objectKey);
        } catch (Exception ex) {
            log.error("async delete minio object failed, objectKey={}", objectKey, ex);
        }
    }
}
