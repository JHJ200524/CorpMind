package org.nageoffer.corpmind.ingestionorch.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import org.nageoffer.corpmind.convention.errorcode.BaseErrorCode;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.exception.ServiceException;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.ingestionorch.application.support.CurrentUser;
import org.nageoffer.corpmind.ingestionorch.application.support.PageSupport;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.DocumentMetaEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.IngestionTaskEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.KnowledgeBaseEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.DocumentMetaMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.IngestionTaskMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.KnowledgeBaseMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.storage.DocumentObjectStorage;
import org.nageoffer.corpmind.ingestionorch.infrastructure.stream.IngestionTaskMessage;
import org.nageoffer.corpmind.ingestionorch.infrastructure.stream.IngestionTaskStreamPublisher;
import org.nageoffer.corpmind.ingestionorch.interfaces.rest.dto.IngestionTaskView;
import org.nageoffer.corpmind.observability.CurrentRequestMetadata;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 入库编排应用服务：受理上传、落库元数据与任务、向 Stream 投递消息；查询与取消均按域隔离。
 * <p>不负责文档解析与向量化，由下游 Worker 消费消息后异步执行。</p>
 */
@Service
public class IngestionOrchApplicationService {

    /** 知识库 / 文档处于可用态。 */
    private static final String STATUS_ACTIVE = "ACTIVE";
    /** 待处理：解析、索引或任务排队。 */
    private static final String STATUS_PENDING = "PENDING";
    /** 任务已被用户取消，不再由 Worker 处理。 */
    private static final String STATUS_CANCELLED = "CANCELLED";

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final DocumentMetaMapper documentMetaMapper;
    private final IngestionTaskMapper ingestionTaskMapper;
    private final DocumentObjectStorage documentObjectStorage;
    private final IngestionTaskStreamPublisher ingestionTaskStreamPublisher;
    private final DomainContextInitializer domainContextInitializer;
    private final CurrentUser currentUser;
    private final IngestionOrchProperties properties;

    /**
     * @param knowledgeBaseMapper       知识库校验
     * @param documentMetaMapper        文档元数据持久化
     * @param ingestionTaskMapper       入库任务持久化
     * @param documentObjectStorage     原始文件对象存储
     * @param ingestionTaskStreamPublisher 任务消息发布（如 Redis Stream）
     * @param domainContextInitializer  域上下文初始化（与 RLS / 审计一致）
     * @param currentUser               当前用户与域
     * @param properties                编排服务配置
     */
    public IngestionOrchApplicationService(KnowledgeBaseMapper knowledgeBaseMapper,
                                           DocumentMetaMapper documentMetaMapper,
                                           IngestionTaskMapper ingestionTaskMapper,
                                           DocumentObjectStorage documentObjectStorage,
                                           IngestionTaskStreamPublisher ingestionTaskStreamPublisher,
                                           DomainContextInitializer domainContextInitializer,
                                           CurrentUser currentUser,
                                           IngestionOrchProperties properties) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.documentMetaMapper = documentMetaMapper;
        this.ingestionTaskMapper = ingestionTaskMapper;
        this.documentObjectStorage = documentObjectStorage;
        this.ingestionTaskStreamPublisher = ingestionTaskStreamPublisher;
        this.domainContextInitializer = domainContextInitializer;
        this.currentUser = currentUser;
        this.properties = properties;
    }

    /**
     * 上传文件至对象存储，写入文档元数据与入库任务，并向 Stream 发布一条待消费消息。
     *
     * @param kbId 目标知识库 ID（须属于当前域且为 ACTIVE）
     * @param file  multipart 文件体
     * @return 新建任务视图（HTTP 202 场景下返回）
     */
    @Transactional
    public IngestionTaskView upload(Long kbId, MultipartFile file) {
        applyCurrentDomain();
        KnowledgeBaseEntity knowledgeBase = requireKnowledgeBase(kbId);
        if (file == null || file.isEmpty()) {
            throw new ClientException("Uploaded file is empty");
        }
        String sourceName = resolveSourceName(file);
        String objectKey = buildObjectKey(knowledgeBase.getId(), sourceName);
        String documentType = detectDocumentType(sourceName);

        try {
            documentObjectStorage.put(properties.getBucket(), objectKey, file);
        } catch (IOException exception) {
            throw new ServiceException("Failed to read uploaded file", exception, BaseErrorCode.SERVICE_ERROR);
        }

        // 文档行：供列表与 Worker 回写解析/索引状态
        DocumentMetaEntity document = new DocumentMetaEntity();
        document.setDomainId(currentUser.domainId());
        document.setKbId(kbId);
        document.setSourceName(sourceName);
        document.setObjectKey(objectKey);
        document.setFileType(documentType);
        document.setFileSize(file.getSize());
        document.setParseStatus(STATUS_PENDING);
        document.setIndexStatus(STATUS_PENDING);
        document.setStatus(STATUS_ACTIVE);
        document.setPreviewMeta("{}");
        document.setMetadataJson("{}");
        documentMetaMapper.insert(document);

        // 任务行：编排侧状态机，与 Stream 消息一一对应
        IngestionTaskEntity task = new IngestionTaskEntity();
        task.setDomainId(currentUser.domainId());
        task.setKbId(kbId);
        task.setDocumentId(document.getId());
        task.setSourceName(sourceName);
        task.setObjectKey(objectKey);
        task.setDocumentType(documentType);
        task.setStatus(STATUS_PENDING);
        task.setProgress(0);
        task.setPayload("{}");
        ingestionTaskMapper.insert(task);

        ingestionTaskStreamPublisher.publish(IngestionTaskMessage.builder()
                .taskId(task.getId())
                .domainId(currentUser.domainId())
                .kbId(kbId)
                .documentId(document.getId())
                .sourceName(sourceName)
                .objectKey(objectKey)
                .documentType(documentType)
                .traceId(CurrentRequestMetadata.requestId())
                .createdAt(task.getCreatedAt())
                .build());
        return toView(task);
    }

    /**
     * 分页查询当前域下的入库任务，可按知识库与状态过滤。
     *
     * @param page     页码
     * @param pageSize 每页条数（经 {@link PageSupport} 归一化）
     * @param kbId     可选，限定知识库
     * @param status   可选，任务状态过滤
     */
    @Transactional(readOnly = true)
    public PageResponse<IngestionTaskView> list(long page, long pageSize, Long kbId, String status) {
        applyCurrentDomain();
        Page<IngestionTaskEntity> result = ingestionTaskMapper.selectPage(PageSupport.page(page, pageSize),
                scopedTaskQuery()
                        .eq(kbId != null, IngestionTaskEntity::getKbId, kbId)
                        .eq(StringUtils.hasText(status), IngestionTaskEntity::getStatus, status)
                        .orderByDesc(IngestionTaskEntity::getCreatedAt));
        return PageSupport.response((Page<IngestionTaskView>) result.convert(this::toView));
    }

    /**
     * 按 ID 获取任务详情，不存在或不在当前域则失败。
     *
     * @param taskId 任务主键
     */
    @Transactional(readOnly = true)
    public IngestionTaskView get(Long taskId) {
        applyCurrentDomain();
        return toView(requireTask(taskId));
    }

    /**
     * 将仍处于 {@code PENDING} 的任务标记为已取消；其他状态拒绝变更。
     *
     * @param taskId 任务主键
     */
    @Transactional
    public void cancel(Long taskId) {
        applyCurrentDomain();
        IngestionTaskEntity task = requireTask(taskId);
        if (!STATUS_PENDING.equals(task.getStatus())) {
            throw new ClientException("Only PENDING ingestion tasks can be cancelled");
        }
        task.setStatus(STATUS_CANCELLED);
        task.setFinishedAt(LocalDateTime.now());
        ingestionTaskMapper.updateById(task);
    }

    /** 加载当前域下指定知识库；不存在或非 ACTIVE 时抛出客户端异常。 */
    private KnowledgeBaseEntity requireKnowledgeBase(Long kbId) {
        KnowledgeBaseEntity entity = knowledgeBaseMapper.selectOne(new LambdaQueryWrapper<KnowledgeBaseEntity>()
                .eq(KnowledgeBaseEntity::getDomainId, currentUser.domainId())
                .eq(KnowledgeBaseEntity::getId, kbId));
        if (entity == null || !STATUS_ACTIVE.equals(entity.getStatus())) {
            throw new ClientException("Knowledge base not found");
        }
        return entity;
    }

    /** 按 ID 加载当前域内任务，不存在则抛出客户端异常。 */
    private IngestionTaskEntity requireTask(Long taskId) {
        IngestionTaskEntity entity = ingestionTaskMapper.selectOne(scopedTaskQuery().eq(IngestionTaskEntity::getId, taskId));
        if (entity == null) {
            throw new ClientException("Ingestion task not found");
        }
        return entity;
    }

    /** 任务查询统一附加 {@code domain_id} 条件。 */
    private LambdaQueryWrapper<IngestionTaskEntity> scopedTaskQuery() {
        return new LambdaQueryWrapper<IngestionTaskEntity>()
                .eq(IngestionTaskEntity::getDomainId, currentUser.domainId());
    }

    /** 持久化实体转 API 视图，不含敏感存储凭证。 */
    private IngestionTaskView toView(IngestionTaskEntity entity) {
        return IngestionTaskView.builder()
                .taskId(entity.getId())
                .kbId(entity.getKbId())
                .documentId(entity.getDocumentId())
                .sourceName(entity.getSourceName())
                .objectKey(entity.getObjectKey())
                .documentType(entity.getDocumentType())
                .status(entity.getStatus())
                .progress(entity.getProgress())
                .errorMessage(entity.getErrorMessage())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .startedAt(entity.getStartedAt())
                .finishedAt(entity.getFinishedAt())
                .build();
    }

    /** 使用原始文件名；缺失或非法时生成占位文件名。 */
    private String resolveSourceName(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        if (!StringUtils.hasText(originalFilename)) {
            return "upload-" + UUID.randomUUID() + ".bin";
        }
        String cleaned = org.springframework.util.StringUtils.cleanPath(originalFilename);
        int separatorIndex = Math.max(cleaned.lastIndexOf('/'), cleaned.lastIndexOf('\\'));
        return separatorIndex >= 0 ? cleaned.substring(separatorIndex + 1) : cleaned;
    }

    /** 对象键：域 / 知识库 / UUID 前缀，避免同名覆盖。 */
    private String buildObjectKey(Long kbId, String sourceName) {
        return "domains/" + currentUser.domainId() + "/knowledge-bases/" + kbId + "/" + UUID.randomUUID() + "-" + sourceName.replace(' ', '_');
    }

    /** 由扩展名推断类型；无扩展名时返回 {@code bin}。 */
    private String detectDocumentType(String sourceName) {
        int index = sourceName.lastIndexOf('.');
        if (index < 0 || index == sourceName.length() - 1) {
            return "bin";
        }
        return sourceName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    /** 与 MyBatis 填充、RLS 策略对齐的域上下文。 */
    private void applyCurrentDomain() {
        domainContextInitializer.applyCurrentDomain();
    }
}
