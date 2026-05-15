package org.nageoffer.corpmind.ingestionorch.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import io.minio.MinioClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ingestion-Orch Spring 配置类。
 * <p>
 * 注册 MyBatis-Plus 拦截器链与 MinIO 客户端，供后续实际上传/下载对象使用。
 * </p>
 */
@Configuration
@EnableConfigurationProperties(IngestionOrchProperties.class)
public class IngestionOrchConfiguration {

    /**
     * MyBatis-Plus 插件入口（分页、乐观锁、多租户等可在此链式追加）。
     *
     * @return 空拦截器实例，占位供后续扩展
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        // 当前无自定义 InnerInterceptor；接入租户插件时在此 add
        return new MybatisPlusInterceptor();
    }

    /**
     * 根据 {@link IngestionOrchProperties#getMinio()} 构建 MinIO Java SDK 客户端。
     *
     * @param properties 绑定 {@code corpmind.ingestion-orch} 的配置 Bean
     * @return 可用于 putObject/getObject 的客户端
     */
    @Bean
    public MinioClient minioClient(IngestionOrchProperties properties) {
        // 使用 endpoint + accessKey/secretKey 创建 Builder 客户端
        return MinioClient.builder()
                .endpoint(properties.getMinio().getEndpoint())
                .credentials(properties.getMinio().getAccessKey(), properties.getMinio().getSecretKey())
                .build();
    }
}
