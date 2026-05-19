package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 对话请求体：同步补全与 SSE 流式共用。
 */
@Data
public class ChatRequestPayload {

    /** 用户问题文本。 */
    @NotBlank
    private String query;

    /** 目标知识库 ID。 */
    @NotNull
    private Long kbId;

    /** 已有会话 ID；为空则自动创建新会话。 */
    private Long sessionId;

    /** 是否流式（REST 层由接口路径区分，字段保留兼容）。 */
    private Boolean stream = true;

    /** 检索 TopK。 */
    @Min(1)
    @Max(50)
    private Integer topK = 10;

    /** 向量相似度阈值。 */
    @Min(0)
    @Max(1)
    private Double retrievalThreshold = 0.7D;

    /** 是否查询改写。 */
    private Boolean enableRewrite = true;

    /** 是否重排序。 */
    private Boolean enableRerank = true;

    /** 是否启用 Agent 工具链。 */
    private Boolean enableAgent = false;
}
