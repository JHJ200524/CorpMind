package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import lombok.Builder;
import lombok.Data;

/** RAG 引用片段视图。 */
@Data
@Builder
public class CitationView {
    private Long docId;
    private String docName;
    private Integer chunkIndex;
    private String text;
    private Double score;
    private Integer pageNumber;
}
