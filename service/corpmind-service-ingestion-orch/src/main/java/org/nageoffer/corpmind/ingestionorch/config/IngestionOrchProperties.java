package org.nageoffer.corpmind.ingestionorch.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ingestion-Orch 配置，前缀 {@code corpmind.ingestion-orch}：Redis Stream Key、MinIO 桶与连接等。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.ingestion-orch")
public class IngestionOrchProperties {

    private String streamKey = "corpmind:ingestion:tasks";

    private String bucket = "rag-source-files";

    private StorageProperties minio = new StorageProperties();

    /** MinIO / S3 兼容存储连接参数。 */
    @Getter
    @Setter
    public static class StorageProperties {

        private String endpoint = "http://localhost:9000";

        private String accessKey = "minioadmin";

        private String secretKey = "minioadmin";
    }
}
