package com.iris.framework.minio.model;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class MinioUploadResult {
    private String objectKey;
    private String accessUrl;
}
