package org.nageoffer.corpmind.ingestionorch.service;

import org.nageoffer.corpmind.ingestionorch.model.request.IngestionTaskCreateRequest;
import org.nageoffer.corpmind.ingestionorch.model.response.IngestionTaskResponse;
import org.nageoffer.corpmind.ingestionorch.model.response.UploadAcceptedResponse;
import org.springframework.web.multipart.MultipartFile;

/** 入库任务编排：创建任务、查询状态、接受上传并返回 MinIO 对象键等。 */
public interface IngestionTaskService {

    IngestionTaskResponse createTask(IngestionTaskCreateRequest request);

    IngestionTaskResponse getTask(Long taskId);

    UploadAcceptedResponse acceptUpload(Long kbId, MultipartFile file);
}
