package com.dokit.notification.kafka;

import com.dokit.common.constants.KafkaTopics;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "true")
public class NotificationEventConsumer {

    private final NotificationService notificationService;

    @KafkaListener(topics = KafkaTopics.DOCUMENT_PROCESSED, groupId = "notification-service")
    public void handleDocumentProcessed(DocumentProcessedEvent event) {
        log.info("Received document processed event for document: {}", event.getDocumentId());
        try {
            notificationService.createFromProcessedEvent(event);
            log.info("Successfully created notification for processed document: {}", event.getDocumentId());
        } catch (Exception e) {
            log.error("Failed to create notification for processed document: {}", event.getDocumentId(), e);
        }
    }

    @KafkaListener(topics = KafkaTopics.DOCUMENT_FAILED, groupId = "notification-service")
    public void handleDocumentFailed(DocumentFailedEvent event) {
        log.info("Received document failed event for document: {}", event.getDocumentId());
        try {
            notificationService.createFromFailedEvent(event);
            log.info("Successfully created notification for failed document: {}", event.getDocumentId());
        } catch (Exception e) {
            log.error("Failed to create notification for failed document: {}", event.getDocumentId(), e);
        }
    }
}
