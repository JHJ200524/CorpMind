package org.nageoffer.corpmind.ingestionorch.service.impl;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.integration.RedisStreamTaskPublisher;
import org.nageoffer.corpmind.ingestionorch.model.message.IngestionTaskMessage;
import org.nageoffer.corpmind.ingestionorch.model.request.IngestionTaskCreateRequest;
import org.nageoffer.corpmind.ingestionorch.model.response.IngestionTaskResponse;
import org.nageoffer.corpmind.ingestionorch.model.response.UploadAcceptedResponse;
import org.nageoffer.corpmind.ingestionorch.service.IngestionTaskService;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * {@link IngestionTaskService} 的默认实现（骨架阶段）。
 * <p>
 * 使用内存自增任务 ID、应用多租户域上下文，并向 Redis Stream 发布编排消息占位逻辑。
 * </p>
 */
@Service
public class IngestionTaskServiceImpl implements IngestionTaskService {

    /** 桩阶段本地任务 ID 序列，持久化接入后应改为数据库主键。 */
    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    /** 将任务载荷写入 Redis Stream（当前为日志占位）。 */
    private final RedisStreamTaskPublisher redisStreamTaskPublisher;

    /** 编排服务配置：Stream Key、默认桶、MinIO 连接等。 */
    private final IngestionOrchProperties properties;

    /** 从网关透传头解析 tenant/user 并写入线程域，供 MyBatis 租户插件使用。 */
    private final DomainContextInitializer domainContextInitializer;

    /**
     * 构造注入编排所需协作组件。
     *
     * @param redisStreamTaskPublisher  任务消息发布器
     * @param properties                编排服务配置（如 MinIO bucket）
     * @param domainContextInitializer  多租户域上下文初始化器
     */
    public IngestionTaskServiceImpl(RedisStreamTaskPublisher redisStreamTaskPublisher,
                                    IngestionOrchProperties properties,
                                    DomainContextInitializer domainContextInitializer) {
        // 保存发布器引用，供 createTask 投递消息
        this.redisStreamTaskPublisher = redisStreamTaskPublisher;
        // 保存配置，供 acceptUpload 返回 bucket 等
        this.properties = properties;
        // 保存域初始化器，各 API 入口先 apply 再访问数据层
        this.domainContextInitializer = domainContextInitializer;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public IngestionTaskResponse createTask(IngestionTaskCreateRequest request) {
        // 将当前请求的租户/用户域写入上下文（与 chat-bff 一致）
        domainContextInitializer.applyCurrentDomain();
        // 生成本地任务 ID（未落库）
        long taskId = ID_SEQUENCE.getAndIncrement();
        // 组装 Stream 消息并发布（桩：仅打日志）
        redisStreamTaskPublisher.publish(IngestionTaskMessage.builder()
                .taskId(taskId)
                .kbId(request.getKbId())
                .documentId(request.getDocumentId())
                .objectKey(request.getObjectKey())
                .sourceName(request.getSourceName())
                .documentType(request.getDocumentType())
                .build());
        // 向调用方返回已受理的占位状态
        return IngestionTaskResponse.builder()
                .taskId(taskId)
                .status("PENDING")
                .progress(0)
                .message("Task accepted by Ingestion-Orch skeleton.")
                .build();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public IngestionTaskResponse getTask(Long taskId) {
        // 查询前同样应用域上下文，避免跨租户误读
        domainContextInitializer.applyCurrentDomain();
        // 未接 IngestionTaskMapper 前固定返回 PENDING 占位
        return IngestionTaskResponse.builder()
                .taskId(taskId)
                .status("PENDING")
                .progress(0)
                .message("Task lookup is stubbed until persistence is wired.")
                .build();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public UploadAcceptedResponse acceptUpload(Long kbId, MultipartFile file) {
        // 上传入口也需租户域，后续写库/写 MinIO 时依赖同一上下文
        domainContextInitializer.applyCurrentDomain();
        // 为本次上传分配占位任务 ID
        long taskId = ID_SEQUENCE.getAndIncrement();
        // 按 kbId/UUID/原始文件名 生成对象键（真实实现应 putObject 到 MinIO）
        String objectKey = kbId + "/" + UUID.randomUUID() + "-" + file.getOriginalFilename();
        // 返回受理结果，供前端随后调用 createTask 携带 objectKey
        return UploadAcceptedResponse.builder()
                .taskId(taskId)
                .fileName(file.getOriginalFilename())
                .objectKey(objectKey)
                .bucket(properties.getBucket())
                .status("UPLOADED_PENDING_TASK")
                .build();
    }
}
