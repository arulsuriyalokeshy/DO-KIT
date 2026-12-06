package com.dokit.metadata.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentResponse {

    private UUID id;
    private String userId;
    private String fileName;
    private String contentType;
    private long fileSize;
    private String status;
    private String storageObjectKey;
    private String storageBucket;
    private int pageCount;
    private int wordCount;
    private int characterCount;
    private int lineCount;
    private int paragraphCount;
    private int sentenceCount;
    private int readingTimeMinutes;
    private String topKeywords;
    private String summary;
    private String reportObjectKey;
    private String extractedTextKey;
    private String errorMessage;
    private int retryCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime processedAt;
}
