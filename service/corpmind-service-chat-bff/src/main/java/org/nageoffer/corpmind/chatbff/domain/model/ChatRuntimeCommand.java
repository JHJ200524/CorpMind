package org.nageoffer.corpmind.chatbff.domain.model;

import java.util.List;
import lombok.Builder;
import lombok.Data;

/**
 * 发往 Agent-Runtime 的对话命令（与 REST/gRPC 解耦）。
 */
@Data
@Builder
public class ChatRuntimeCommand {
    /** 用户问题。 */
    private String query;

    /** 知识库 ID。 */
    private Long kbId;

    /** 链路追踪 ID。 */
    private String traceId;

    /** 租户域 ID。 */
    private Long domainId;

    /** 用户 ID。 */
    private Long userId;

    /** 角色编码列表。 */
    private List<String> roles;

    /** 会话 ID。 */
    private Long sessionId;

    /** 轮次 ID（conversations 主键）。 */
    private Long turnId;

    /** 是否流式模式。 */
    private boolean stream;

    /** 检索 TopK。 */
    private int topK;

    /** 相似度阈值。 */
    private double retrievalThreshold;

    private boolean enableRewrite;
    private boolean enableRerank;
    private boolean enableAgent;
}
