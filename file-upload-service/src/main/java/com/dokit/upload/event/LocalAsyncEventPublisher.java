package com.dokit.upload.event;

import com.dokit.common.event.DocumentUploadedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * Standalone/No-Docker event dispatcher: registers metadata synchronously so clients see the document
 * immediately, then triggers Processing Service asynchronously on a background thread.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class LocalAsyncEventPublisher implements DocumentEventPublisher {

    private final RestTemplate restTemplate;

    @Value("${dokit.services.metadata-url:http://localhost:8083}")
    private String metadataServiceUrl;

    @Value("${dokit.services.processing-url:http://localhost:8084}")
    private String processingServiceUrl;

    @Override
    public void publishUploadEvent(DocumentUploadedEvent event) {
        try {
            String metadataEndpoint = metadataServiceUrl + "/api/documents/internal/events/uploaded";
            restTemplate.postForEntity(metadataEndpoint, event, Void.class);
            log.info("Dispatched DocumentUploadedEvent to Metadata Service: documentId={}", event.getDocumentId());
        } catch (Exception e) {
            log.warn("Could not reach Metadata Service at {}: {}", metadataServiceUrl, e.getMessage());
        }

        triggerProcessingAsync(event);
    }

    @Async("uploadTaskExecutor")
    public void triggerProcessingAsync(DocumentUploadedEvent event) {
        try {
            String processingEndpoint = processingServiceUrl + "/api/processing/internal/events/uploaded";
            restTemplate.postForEntity(processingEndpoint, event, Void.class);
            log.info("Dispatched DocumentUploadedEvent to Processing Service: documentId={}", event.getDocumentId());
        } catch (Exception e) {
            log.warn("Could not reach Processing Service at {}: {}", processingServiceUrl, e.getMessage());
        }
    }
}
