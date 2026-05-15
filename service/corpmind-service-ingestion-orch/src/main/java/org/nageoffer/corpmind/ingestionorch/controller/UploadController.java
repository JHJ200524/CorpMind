package org.nageoffer.corpmind.ingestionorch.controller;

import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.ingestionorch.model.response.UploadAcceptedResponse;
import org.nageoffer.corpmind.ingestionorch.service.IngestionTaskService;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 多部分表单文件上传 API。
 * <p>
 * 接收知识库 ID 与文件流，返回生成的 objectKey、bucket 与占位 taskId（桩阶段未实际上传 MinIO）。
 * </p>
 */
@RestController
@RequestMapping("/api/ingestion/uploads")
public class UploadController {

    /** 与任务 API 共用同一编排服务。 */
    private final IngestionTaskService ingestionTaskService;

    /**
     * @param ingestionTaskService 处理上传受理逻辑的服务 Bean
     */
    public UploadController(IngestionTaskService ingestionTaskService) {
        // 保存服务引用供 upload 端点调用
        this.ingestionTaskService = ingestionTaskService;
    }

    /**
     * 接受 {@code multipart/form-data} 上传。
     *
     * @param kbId 目标知识库 ID（表单字段名 {@code kbId}）
     * @param file 上传文件（表单字段名 {@code file}）
     * @return 受理结果：文件名、objectKey、bucket、状态等
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<UploadAcceptedResponse> upload(@RequestParam("kbId") Long kbId,
                                                 @RequestParam("file") MultipartFile file) {
        // 生成 objectKey 并返回，后续客户端再 POST createTask
        return Results.success(ingestionTaskService.acceptUpload(kbId, file));
    }
}
