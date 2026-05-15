package org.nageoffer.corpmind.ingestionorch.service;

import org.nageoffer.corpmind.ingestionorch.model.request.IngestionTaskCreateRequest;
import org.nageoffer.corpmind.ingestionorch.model.response.IngestionTaskResponse;
import org.nageoffer.corpmind.ingestionorch.model.response.UploadAcceptedResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 入库任务编排领域服务接口。
 * <p>
 * 定义任务创建、状态查询与上传受理能力；由 {@link org.nageoffer.corpmind.ingestionorch.service.impl.IngestionTaskServiceImpl} 实现。
 * </p>
 */
public interface IngestionTaskService {

    /**
     * 受理入库任务并投递到下游流（如 Redis Stream）。
     *
     * @param request 任务创建参数（知识库、对象键、文档元数据等）
     * @return 含任务 id 与状态的响应
     */
    IngestionTaskResponse createTask(IngestionTaskCreateRequest request);

    /**
     * 查询任务进度与状态。
     *
     * @param taskId 任务主键
     * @return 任务状态视图
     */
    IngestionTaskResponse getTask(Long taskId);

    /**
     * 接受 multipart 上传并生成 objectKey 与关联任务占位信息。
     *
     * @param kbId 知识库 id
     * @param file 上传文件
     * @return 含 bucket、objectKey 等上传受理信息
     */
    UploadAcceptedResponse acceptUpload(Long kbId, MultipartFile file);
}
