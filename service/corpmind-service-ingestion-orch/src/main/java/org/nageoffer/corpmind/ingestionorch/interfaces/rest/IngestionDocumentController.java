package org.nageoffer.corpmind.ingestionorch.interfaces.rest;

import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.ingestionorch.application.service.IngestionOrchApplicationService;
import org.nageoffer.corpmind.ingestionorch.interfaces.rest.dto.IngestionTaskView;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 知识库文档上传 REST：multipart 上传后返回已创建的入库任务摘要。
 */
@RestController
@RequestMapping("/api/v1/knowledge-bases")
public class IngestionDocumentController {

    private final IngestionOrchApplicationService ingestionOrchApplicationService;

    public IngestionDocumentController(IngestionOrchApplicationService ingestionOrchApplicationService) {
        this.ingestionOrchApplicationService = ingestionOrchApplicationService;
    }

    /**
     * 向指定知识库上传原始文件，落库并投递异步入库任务。
     *
     * @param kbId 知识库 ID
     * @param file 表单字段名 {@code file}
     * @return 统一包装的新建任务视图
     */
    @PostMapping(value = "/{kbId}/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Result<IngestionTaskView> upload(@PathVariable Long kbId,
                                            @RequestPart("file") MultipartFile file) {
        return Results.success(ingestionOrchApplicationService.upload(kbId, file));
    }
}
