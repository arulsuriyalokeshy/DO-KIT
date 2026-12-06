package com.dokit.upload.service;

import java.io.InputStream;

/**
 * Abstraction for document object storage (MinIO in Docker mode, local filesystem in standalone mode).
 */
public interface StorageService {

    String store(String bucket, String objectKey, InputStream inputStream, long size, String contentType);

    InputStream retrieve(String bucket, String objectKey);

    void delete(String bucket, String objectKey);

    boolean exists(String bucket, String objectKey);
}
