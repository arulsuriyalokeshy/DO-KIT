package com.dokit.processing.dto;

import lombok.Data;

@Data
public class DocumentMetadataSnapshot {
    private String id;
    private String userId;
    private String fileName;
    private String contentType;
    private long fileSize;
    private String status;
    private String storageObjectKey;
    private String storageBucket;
    private String reportObjectKey;
    private String extractedTextKey;
    private int retryCount;
}
