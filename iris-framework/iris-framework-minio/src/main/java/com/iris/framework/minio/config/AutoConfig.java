package com.iris.framework.minio.config;

import com.iris.framework.minio.properties.MinIOProperties;
import com.iris.framework.minio.service.MinioServer;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(MinIOProperties.class)
public class AutoConfig {

    @Bean
    @ConditionalOnMissingBean
    public MinioClient minioClient(MinIOProperties properties) {
        requireText(properties.getEndpoint(), "iris.minio.endpoint");
        requireText(properties.getAccessKey(), "iris.minio.access-key");
        requireText(properties.getSecretKey(), "iris.minio.secret-key");
        MinioClient client = MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
        log.info("MinIO 客户端初始化完成，endpoint={}", properties.getEndpoint());
        return client;
    }

    @Bean
    @ConditionalOnMissingBean
    public MinioServer minioServer(MinioClient minioClient, MinIOProperties properties) {
        return new MinioServer(minioClient, properties);
    }

    @Bean
    public MinioBucketInitializer minioBucketInitializer(MinioClient minioClient, MinIOProperties properties) {
        return new MinioBucketInitializer(minioClient, properties);
    }

    private static void requireText(String value, String propertyName) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(propertyName + " 未配置");
        }
    }
}
