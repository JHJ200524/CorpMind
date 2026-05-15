package org.nageoffer.corpmind.ingestionorch.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import io.minio.MinioClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 入库编排服务配置：MyBatis-Plus 与 MinIO 客户端。
 */
@Configuration
@EnableConfigurationProperties(IngestionOrchProperties.class)
public class IngestionOrchConfiguration {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        return new MybatisPlusInterceptor();
    }

    @Bean
    public MinioClient minioClient(IngestionOrchProperties properties) {
        return MinioClient.builder()
                .endpoint(properties.getMinio().getEndpoint())
                .credentials(properties.getMinio().getAccessKey(), properties.getMinio().getSecretKey())
                .build();
    }
}
