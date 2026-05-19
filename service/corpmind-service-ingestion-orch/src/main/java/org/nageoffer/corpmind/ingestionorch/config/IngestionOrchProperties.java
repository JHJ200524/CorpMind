package org.nageoffer.corpmind.ingestionorch.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 入库编排服务运行时配置（前缀 {@code corpmind.ingestion-orch}）。
 * <p>涵盖任务流 Stream 键、对象存储桶名及 MinIO 连接参数。</p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.ingestion-orch")
public class IngestionOrchProperties {

    /** Redis Stream 键，Worker 消费侧需与此一致。 */
    private String streamKey = "corpmind:ingestion:tasks";

    /** 原始文档上传桶名，需与 MinIO 中实际桶一致。 */
    private String bucket = "rag-source-files";

    /** MinIO 访问参数。 */
    private StorageProperties minio = new StorageProperties();

    /**
     * MinIO 连接与凭证，用于编排服务写入上传文件。
     */
    @Getter
    @Setter
    public static class StorageProperties {

        /** MinIO API 地址，例如 {@code http://host:9000}。 */
        private String endpoint = "http://localhost:9000";

        /** 访问密钥 ID。 */
        private String accessKey = "minioadmin";

        /** 访问密钥 Secret。 */
        private String secretKey = "minioadmin";
    }
}
