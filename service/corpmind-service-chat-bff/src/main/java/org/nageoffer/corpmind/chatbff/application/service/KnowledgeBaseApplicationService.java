package org.nageoffer.corpmind.chatbff.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Map;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.application.support.PageSupport;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.DocumentMetaEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.KnowledgeBaseEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.DocumentMetaMapper;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.KnowledgeBaseMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.DocumentPreviewView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.DocumentView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseUpdateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseView;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 知识库与文档元数据 CRUD、统计与预览查询（租户域内）。
 */
@Service
public class KnowledgeBaseApplicationService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DELETED = "DELETED";

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final DocumentMetaMapper documentMetaMapper;
    private final CurrentUser currentUser;
    private final DomainContextInitializer domainContextInitializer;

    public KnowledgeBaseApplicationService(KnowledgeBaseMapper knowledgeBaseMapper,
                                           DocumentMetaMapper documentMetaMapper,
                                           CurrentUser currentUser,
                                           DomainContextInitializer domainContextInitializer) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.documentMetaMapper = documentMetaMapper;
        this.currentUser = currentUser;
        this.domainContextInitializer = domainContextInitializer;
    }

    @Transactional(readOnly = true)
    public PageResponse<KnowledgeBaseView> list(long page, long pageSize, String keyword, String status) {
        applyCurrentDomain();
        Page<KnowledgeBaseEntity> result = knowledgeBaseMapper.selectPage(PageSupport.page(page, pageSize),
                scopedKbQuery()
                        .ne(KnowledgeBaseEntity::getStatus, STATUS_DELETED)
                        .eq(StringUtils.hasText(status), KnowledgeBaseEntity::getStatus, status)
                        .and(StringUtils.hasText(keyword), wrapper -> wrapper
                                .like(KnowledgeBaseEntity::getName, keyword)
                                .or()
                                .like(KnowledgeBaseEntity::getDescription, keyword))
                        .orderByDesc(KnowledgeBaseEntity::getUpdatedAt));
        return PageSupport.response((Page<KnowledgeBaseView>) result.convert(this::toView));
    }

    @Transactional
    public KnowledgeBaseView create(KnowledgeBaseCreateRequest request) {
        applyCurrentDomain();
        KnowledgeBaseEntity entity = new KnowledgeBaseEntity();
        entity.setDomainId(currentUser.domainId());
        entity.setCode(request.getCode());
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setVisibility(defaultString(request.getVisibility(), "PRIVATE"));
        entity.setChunkStrategy(defaultString(request.getChunkStrategy(), "DEFAULT"));
        entity.setChunkSize(defaultInteger(request.getChunkSize(), 512));
        entity.setChunkOverlap(defaultInteger(request.getChunkOverlap(), 64));
        entity.setChunkConfig("{}");
        entity.setRetrievalConfig("{}");
        entity.setEmbeddingModel(request.getEmbeddingModel());
        entity.setStatus(STATUS_ACTIVE);
        knowledgeBaseMapper.insert(entity);
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public KnowledgeBaseView get(Long kbId) {
        applyCurrentDomain();
        return toView(requireKnowledgeBase(kbId));
    }

    @Transactional
    public KnowledgeBaseView update(Long kbId, KnowledgeBaseUpdateRequest request) {
        applyCurrentDomain();
        KnowledgeBaseEntity entity = requireKnowledgeBase(kbId);
        if (request.getName() != null) {
            entity.setName(request.getName());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getVisibility() != null) {
            entity.setVisibility(request.getVisibility());
        }
        if (request.getStatus() != null) {
            entity.setStatus(request.getStatus());
        }
        if (request.getChunkSize() != null) {
            entity.setChunkSize(request.getChunkSize());
        }
        if (request.getChunkOverlap() != null) {
            entity.setChunkOverlap(request.getChunkOverlap());
        }
        if (request.getEmbeddingModel() != null) {
            entity.setEmbeddingModel(request.getEmbeddingModel());
        }
        knowledgeBaseMapper.updateById(entity);
        return toView(entity);
    }

    @Transactional
    public void softDelete(Long kbId) {
        applyCurrentDomain();
        KnowledgeBaseEntity entity = requireKnowledgeBase(kbId);
        entity.setStatus(STATUS_DELETED);
        knowledgeBaseMapper.updateById(entity);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> statistics(Long kbId) {
        applyCurrentDomain();
        requireKnowledgeBase(kbId);
        Long documents = documentMetaMapper.selectCount(scopedDocQuery(kbId).ne(DocumentMetaEntity::getStatus, STATUS_DELETED));
        return Map.of("kbId", kbId, "documents", documents);
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentView> listDocuments(Long kbId, long page, long pageSize, String keyword, String status) {
        applyCurrentDomain();
        requireKnowledgeBase(kbId);
        Page<DocumentMetaEntity> result = documentMetaMapper.selectPage(PageSupport.page(page, pageSize),
                scopedDocQuery(kbId)
                        .ne(DocumentMetaEntity::getStatus, STATUS_DELETED)
                        .eq(StringUtils.hasText(status), DocumentMetaEntity::getIndexStatus, status)
                        .like(StringUtils.hasText(keyword), DocumentMetaEntity::getSourceName, keyword)
                        .orderByDesc(DocumentMetaEntity::getCreatedAt));
        return PageSupport.response((Page<DocumentView>) result.convert(this::toDocumentView));
    }

    @Transactional(readOnly = true)
    public DocumentView getDocument(Long kbId, Long documentId) {
        applyCurrentDomain();
        return toDocumentView(requireDocument(kbId, documentId));
    }

    @Transactional(readOnly = true)
    public DocumentPreviewView previewDocument(Long kbId, Long documentId) {
        applyCurrentDomain();
        DocumentMetaEntity entity = requireDocument(kbId, documentId);
        return DocumentPreviewView.builder()
                .documentId(entity.getId())
                .sourceName(entity.getSourceName())
                .objectKey(entity.getObjectKey())
                .previewSummary(entity.getPreviewSummary())
                .previewMeta(entity.getPreviewMeta())
                .build();
    }

    @Transactional
    public void softDeleteDocument(Long kbId, Long documentId) {
        applyCurrentDomain();
        DocumentMetaEntity entity = requireDocument(kbId, documentId);
        entity.setStatus(STATUS_DELETED);
        documentMetaMapper.updateById(entity);
    }

    /**
     * <p><b>方法职责：</b>加载当前域内有效知识库，供对话/会话等场景前置校验。</p>
     * <p><b>异常兜底：</b>不存在或已删除 → {@link ClientException}。</p>
     * <p><b>返回含义：</b>持久化实体。</p>
     */
    public KnowledgeBaseEntity requireKnowledgeBase(Long kbId) {
        KnowledgeBaseEntity entity = knowledgeBaseMapper.selectOne(scopedKbQuery().eq(KnowledgeBaseEntity::getId, kbId));
        if (entity == null || STATUS_DELETED.equals(entity.getStatus())) {
            throw new ClientException("Knowledge base not found");
        }
        return entity;
    }

    private DocumentMetaEntity requireDocument(Long kbId, Long documentId) {
        DocumentMetaEntity entity = documentMetaMapper.selectOne(scopedDocQuery(kbId).eq(DocumentMetaEntity::getId, documentId));
        if (entity == null || STATUS_DELETED.equals(entity.getStatus())) {
            throw new ClientException("Document not found");
        }
        return entity;
    }

    private LambdaQueryWrapper<KnowledgeBaseEntity> scopedKbQuery() {
        return new LambdaQueryWrapper<KnowledgeBaseEntity>().eq(KnowledgeBaseEntity::getDomainId, currentUser.domainId());
    }

    private LambdaQueryWrapper<DocumentMetaEntity> scopedDocQuery(Long kbId) {
        return new LambdaQueryWrapper<DocumentMetaEntity>()
                .eq(DocumentMetaEntity::getDomainId, currentUser.domainId())
                .eq(DocumentMetaEntity::getKbId, kbId);
    }

    private KnowledgeBaseView toView(KnowledgeBaseEntity entity) {
        return KnowledgeBaseView.builder()
                .kbId(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .visibility(entity.getVisibility())
                .chunkStrategy(entity.getChunkStrategy())
                .chunkSize(entity.getChunkSize())
                .chunkOverlap(entity.getChunkOverlap())
                .embeddingModel(entity.getEmbeddingModel())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private DocumentView toDocumentView(DocumentMetaEntity entity) {
        return DocumentView.builder()
                .documentId(entity.getId())
                .kbId(entity.getKbId())
                .sourceName(entity.getSourceName())
                .fileType(entity.getFileType())
                .fileSize(entity.getFileSize())
                .parseStatus(entity.getParseStatus())
                .indexStatus(entity.getIndexStatus())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String defaultString(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private Integer defaultInteger(Integer value, Integer fallback) {
        return value == null ? fallback : value;
    }

    private void applyCurrentDomain() {
        domainContextInitializer.applyCurrentDomain();
    }
}
