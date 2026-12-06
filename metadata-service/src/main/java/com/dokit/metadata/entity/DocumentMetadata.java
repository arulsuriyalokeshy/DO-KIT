package com.dokit.metadata.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "documents", indexes = {
        @Index(name = "idx_documents_user_id", columnList = "userId"),
        @Index(name = "idx_documents_status", columnList = "status")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentMetadata {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String fileName;

    private String contentType;
    private long fileSize;

    @Column(nullable = false)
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

    @Column(length = 1000)
    private String topKeywords;

    @Column(length = 2000)
    private String summary;

    private String reportObjectKey;
    private String extractedTextKey;

    @Column(length = 1000)
    private String errorMessage;

    @Builder.Default
    private int retryCount = 0;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime processedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
