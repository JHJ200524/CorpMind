package org.nageoffer.corpmind.ingestionorch.infrastructure.storage;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import java.io.IOException;
import java.io.InputStream;
import org.nageoffer.corpmind.convention.errorcode.BaseErrorCode;
import org.nageoffer.corpmind.convention.exception.ServiceException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * 使用 MinIO SDK 将上传文件写入对象存储；IO 异常原样抛出，其余包装为 {@link ServiceException}。
 */
@Component
public class MinioDocumentObjectStorage implements DocumentObjectStorage {

    private final MinioClient minioClient;

    public MinioDocumentObjectStorage(MinioClient minioClient) {
        this.minioClient = minioClient;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void put(String bucket, String objectKey, MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream()) {
            // 流式上传，避免整文件读入内存
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(inputStream, file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ServiceException("Failed to store uploaded document", exception, BaseErrorCode.SERVICE_ERROR);
        }
    }
}
