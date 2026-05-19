package org.nageoffer.corpmind.ingestionorch.config;

import io.minio.MinioClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 入库编排模块 Spring 配置：注册属性绑定与 MinIO 客户端。
 */
@Configuration
@EnableConfigurationProperties(IngestionOrchProperties.class)
public class IngestionOrchConfiguration {

    /**
     * 构建与 {@link IngestionOrchProperties#getMinio()} 一致的 MinIO 客户端，供文档对象存储使用。
     *
     * @param properties 编排服务配置
     * @return 已配置 endpoint 与凭证的 {@link MinioClient}
     */
    @Bean
    public MinioClient minioClient(IngestionOrchProperties properties) {
        return MinioClient.builder()
                .endpoint(properties.getMinio().getEndpoint())
                .credentials(properties.getMinio().getAccessKey(), properties.getMinio().getSecretKey())
                .build();
    }
}
