package com.dokit.processing.event;

import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class RestProcessingEventDispatcher implements ProcessingEventDispatcher {

    private final RestTemplate restTemplate;

    @Value("${dokit.services.metadata-url:http://localhost:8083}")
    private String metadataServiceUrl;

    @Value("${dokit.services.notification-url:http://localhost:8085}")
    private String notificationServiceUrl;

    @Override
    public void dispatchProcessingStarted(DocumentProcessingStartedEvent event) {
        postSafely(metadataServiceUrl + "/api/documents/internal/events/processing", event, "Metadata(PROCESSING)");
    }

    @Override
    public void dispatchProcessed(DocumentProcessedEvent event) {
        postSafely(metadataServiceUrl + "/api/documents/internal/events/processed", event, "Metadata(COMPLETED)");
        postSafely(notificationServiceUrl + "/api/notifications/internal/events/processed", event, "Notification(SUCCESS)");
    }

    @Override
    public void dispatchFailed(DocumentFailedEvent event) {
        postSafely(metadataServiceUrl + "/api/documents/internal/events/failed", event, "Metadata(FAILED)");
        postSafely(notificationServiceUrl + "/api/notifications/internal/events/failed", event, "Notification(FAILURE)");
    }

    private void postSafely(String url, Object payload, String label) {
        try {
            restTemplate.postForEntity(url, payload, Void.class);
            log.debug("Dispatched {} to {}", label, url);
        } catch (Exception e) {
            log.warn("Failed to dispatch {} to {}: {}", label, url, e.getMessage());
        }
    }
}
