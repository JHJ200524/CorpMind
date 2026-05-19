package org.nageoffer.corpmind.ingestionorch.interfaces.rest;

import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.ingestionorch.application.service.IngestionOrchApplicationService;
import org.nageoffer.corpmind.ingestionorch.interfaces.rest.dto.IngestionTaskView;
import org.nageoffer.corpmind.web.Results;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 入库任务查询与取消 REST：列表、详情、删除（语义为取消待处理任务）。
 */
@RestController
@RequestMapping("/api/v1/ingestion/tasks")
public class IngestionTaskController {

    private final IngestionOrchApplicationService ingestionOrchApplicationService;

    public IngestionTaskController(IngestionOrchApplicationService ingestionOrchApplicationService) {
        this.ingestionOrchApplicationService = ingestionOrchApplicationService;
    }

    /**
     * 分页列出当前域入库任务。
     *
     * @param page      页码，默认 1
     * @param pageSize  每页条数，默认 20
     * @param kbId      可选，按知识库过滤
     * @param status    可选，按任务状态过滤
     */
    @GetMapping
    public Result<PageResponse<IngestionTaskView>> list(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(name = "page_size", defaultValue = "20") long pageSize,
                                                        @RequestParam(name = "kb_id", required = false) Long kbId,
                                                        @RequestParam(required = false) String status) {
        return Results.success(ingestionOrchApplicationService.list(page, pageSize, kbId, status));
    }

    /**
     * 按任务 ID 查询详情（当前域内）。
     *
     * @param taskId 任务主键
     */
    @GetMapping("/{taskId}")
    public Result<IngestionTaskView> get(@PathVariable Long taskId) {
        return Results.success(ingestionOrchApplicationService.get(taskId));
    }

    /**
     * 取消仍处于待处理状态的任务；成功时返回空 data。
     *
     * @param taskId 任务主键
     */
    @DeleteMapping("/{taskId}")
    public Result<Void> cancel(@PathVariable Long taskId) {
        ingestionOrchApplicationService.cancel(taskId);
        return Results.success();
    }
}
