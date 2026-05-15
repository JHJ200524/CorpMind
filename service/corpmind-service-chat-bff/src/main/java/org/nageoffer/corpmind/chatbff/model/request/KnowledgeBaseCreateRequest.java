package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * POST /api/kbs 请求体：定义知识库元数据及文档入库时的默认分块策略。
 * <p>校验在 Controller {@code @Valid} 阶段执行；未传字段时 {@code chunkSize}/{@code chunkOverlap} 使用下方默认值。
 */
@Data
public class KnowledgeBaseCreateRequest {

    /**
     * 知识库业务唯一编码（租户内唯一，建议小写+下划线，如 {@code hr_policy_2024}）。
     * 用于配置引用、Ingestion 任务路由；不可为空字符串。
     */
    @NotBlank
    private String code;

    /**
     * 展示名称，面向管理员/终端用户（如「人力资源制度库」）。
     */
    @NotBlank
    private String name;

    /**
     * 可选说明：用途、数据来源、更新频率等；不参与检索，仅元数据展示。
     */
    private String description;

    /**
     * 分块算法标识，由 Ingestion-Orch / 向量管线解析（如 {@code fixed}、{@code recursive}）。
     * 具体枚举以入库服务文档为准；BFF 仅透传至持久化与下游任务。
     */
    @NotBlank
    private String chunkStrategy;

    /**
     * 单块目标长度（字符或 token，与 chunkStrategy 约定一致）。
     * 范围 [64, 4096]；默认 512。过小碎片多、过大召回粒度粗。
     */
    @Min(64)
    @Max(4096)
    private Integer chunkSize = 512;

    /**
     * 相邻块重叠长度，用于避免句子在块边界被截断。
     * 范围 [0, 1024]；默认 64。实践中宜小于 {@link #chunkSize}，否则冗余显著增加。
     */
    @Min(0)
    @Max(1024)
    private Integer chunkOverlap = 64;
}
