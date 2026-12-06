package com.dokit.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Kafka event published when processing begins on a document.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentProcessingStartedEvent {

    private String eventId;
    private String documentId;
    private String userId;
    private String fileName;
    private int retryCount;
    private LocalDateTime startedAt;
}
