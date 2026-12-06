package com.dokit.processing.service;

import java.io.InputStream;

public interface StorageService {

    String store(String bucket, String objectKey, InputStream inputStream, long size, String contentType);

    InputStream retrieve(String bucket, String objectKey);

    boolean exists(String bucket, String objectKey);
}
