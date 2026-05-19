package org.nageoffer.corpmind.ingestionorch.infrastructure.storage;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

/**
 * 原始上传文件对象存储抽象：编排服务只依赖此接口，便于替换 MinIO / S3 等实现。
 */
public interface DocumentObjectStorage {

    /**
     * 将 multipart 文件流式写入指定桶与对象键。
     *
     * @param bucket    桶名
     * @param objectKey 对象键（路径唯一）
     * @param file      上传文件
     * @throws IOException 读取请求体或网络 IO 失败
     */
    void put(String bucket, String objectKey, MultipartFile file) throws IOException;
}
