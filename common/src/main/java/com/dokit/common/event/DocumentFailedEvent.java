package com.dokit.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Kafka event published when document processing fails.
 * Consumed by Metadata Service (to update status) and Notification Service (to alert user).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentFailedEvent {

    private String eventId;
    private String documentId;
    private String userId;
    private String fileName;
    private String errorMessage;
    private int retryCount;
    private LocalDateTime failedAt;
}

