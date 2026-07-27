package com.iris.file.service;

public interface MinioCleanupService {
    void deleteObjectAsync(String objectKey);
}
