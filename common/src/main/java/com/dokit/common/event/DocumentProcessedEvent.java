package com.dokit.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Kafka event published when document processing completes successfully.
 * Consumed by Metadata Service (to update status) and Notification Service (to notify user).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentProcessedEvent {

    private String eventId;
    private String documentId;
    private String userId;
    private String fileName;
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
    private LocalDateTime processedAt;
}
