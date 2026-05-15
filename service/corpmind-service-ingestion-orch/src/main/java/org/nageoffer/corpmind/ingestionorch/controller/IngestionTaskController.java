package org.nageoffer.corpmind.ingestionorch.controller;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.ingestionorch.model.request.IngestionTaskCreateRequest;
import org.nageoffer.corpmind.ingestionorch.model.response.IngestionTaskResponse;
import org.nageoffer.corpmind.ingestionorch.service.IngestionTaskService;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 入库任务 REST API：创建任务与按 ID 查询进度。
 * <p>
 * 路径前缀 {@code /api/ingestion/tasks}，统一包装为 {@link Result}。
 * </p>
 */
@RestController
@RequestMapping("/api/ingestion/tasks")
public class IngestionTaskController {

    /** 任务编排业务门面。 */
    private final IngestionTaskService ingestionTaskService;

    /**
     * 注入任务服务实现。
     *
     * @param ingestionTaskService Spring 容器中的 {@link IngestionTaskService} Bean
     */
    public IngestionTaskController(IngestionTaskService ingestionTaskService) {
        // 构造器注入，便于单测替换 Mock
        this.ingestionTaskService = ingestionTaskService;
    }

    /**
     * 创建入库编排任务（对象已上传后，携带 objectKey 等元数据）。
     *
     * @param request 经 {@code @Valid} 校验的创建请求体
     * @return 统一成功包装的任务受理响应
     */
    @PostMapping
    public Result<IngestionTaskResponse> createTask(@Valid @RequestBody IngestionTaskCreateRequest request) {
        // 委托 Service 落域、发消息并返回 taskId/status
        return Results.success(ingestionTaskService.createTask(request));
    }

    /**
     * 按任务 ID 查询当前状态与进度。
     *
     * @param taskId 路径中的任务主键
     * @return 统一成功包装的任务视图
     */
    @GetMapping("/{taskId}")
    public Result<IngestionTaskResponse> getTask(@PathVariable Long taskId) {
        // 委托 Service 查询（桩阶段为固定 PENDING）
        return Results.success(ingestionTaskService.getTask(taskId));
    }
}
