package com.dokit.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Kafka event published when a document is successfully uploaded to MinIO.
 * Consumed by Metadata Service (to create record) and Processing Service (to start extraction).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentUploadedEvent {

    private String eventId;
    private String documentId;
    private String userId;
    private String fileName;
    private String contentType;
    private long fileSize;
    private String minioObjectKey;
    private String minioBucket;
    private LocalDateTime uploadedAt;
}

