package com.dokit.upload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadResponse {
    private String documentId;
    private String fileName;
    private String contentType;
    private long fileSize;
    private String status;
    private String storageBucket;
    private String storageObjectKey;
    private LocalDateTime uploadedAt;
}
