package org.nageoffer.corpmind.ingestionorch.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 绑定配置前缀 {@code corpmind.ingestion-orch} 的编排服务属性。
 * <p>
 * 包含 Redis Stream 键名、默认对象存储桶及 MinIO 连接参数。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.ingestion-orch")
public class IngestionOrchProperties {

    /** Redis Stream 键，消费者组从此流拉取入库任务。 */
    private String streamKey = "corpmind:ingestion:tasks";

    /** 源文件默认存储桶名（与 MinIO bucket 一致）。 */
    private String bucket = "rag-source-files";

    /** MinIO / S3 兼容存储连接子配置。 */
    private StorageProperties minio = new StorageProperties();

    /**
     * 对象存储连接参数（endpoint 与访问密钥）。
     */
    @Getter
    @Setter
    public static class StorageProperties {

        /** MinIO API 地址，如 {@code http://localhost:9000}。 */
        private String endpoint = "http://localhost:9000";

        /** 访问密钥 ID。 */
        private String accessKey = "minioadmin";

        /** 访问密钥 Secret。 */
        private String secretKey = "minioadmin";
    }
}
