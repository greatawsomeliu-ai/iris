package com.iris.framework.minio.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.minio")
public class MinIOProperties {
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    /** 是否对桶开启匿名可读（互联网可直接下载） */
    private boolean publicRead = true;
    /**
     * 对外访问根地址；为空则使用 endpoint。
     * 例如 MinIO 对内是 http://127.0.0.1:9000，对外是 https://file.example.com
     */
    private String publicBaseUrl;
    /** 私有模式下 presigned 访问链接有效期（分钟） */
    private int presignedUrlExpireMinutes = 60;
}
