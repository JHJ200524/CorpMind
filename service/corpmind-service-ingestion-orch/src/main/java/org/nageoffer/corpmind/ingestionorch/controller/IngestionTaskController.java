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

/** 入库任务创建与查询 API。 */
@RestController
@RequestMapping("/api/ingestion/tasks")
public class IngestionTaskController {

    private final IngestionTaskService ingestionTaskService;

    public IngestionTaskController(IngestionTaskService ingestionTaskService) {
        this.ingestionTaskService = ingestionTaskService;
    }

    @PostMapping
    public Result<IngestionTaskResponse> createTask(@Valid @RequestBody IngestionTaskCreateRequest request) {
        return Results.success(ingestionTaskService.createTask(request));
    }

    @GetMapping("/{taskId}")
    public Result<IngestionTaskResponse> getTask(@PathVariable Long taskId) {
        return Results.success(ingestionTaskService.getTask(taskId));
    }
}
