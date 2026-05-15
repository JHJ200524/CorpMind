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

/** 多部分文件上传入口：接收 kbId 与文件，委托服务生成对象键与任务占位信息。 */
@RestController
@RequestMapping("/api/ingestion/uploads")
public class UploadController {

    private final IngestionTaskService ingestionTaskService;

    public UploadController(IngestionTaskService ingestionTaskService) {
        this.ingestionTaskService = ingestionTaskService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<UploadAcceptedResponse> upload(@RequestParam("kbId") Long kbId,
                                                 @RequestParam("file") MultipartFile file) {
        return Results.success(ingestionTaskService.acceptUpload(kbId, file));
    }
}
