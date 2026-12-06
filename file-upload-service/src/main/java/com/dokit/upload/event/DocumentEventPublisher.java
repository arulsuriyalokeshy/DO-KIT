package com.dokit.upload.event;

import com.dokit.common.event.DocumentUploadedEvent;

/**
 * Publishes DocumentUploadedEvent either to Kafka (Docker mode) or via REST/async (local mode).
 */
public interface DocumentEventPublisher {

    void publishUploadEvent(DocumentUploadedEvent event);
}
