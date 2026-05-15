package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/** 会话摘要信息（列表/创建返回）。 */
@Data
@Builder
public class SessionResponse {

    private Long id;

    private Long kbId;

    private String title;

    private String status;
}
