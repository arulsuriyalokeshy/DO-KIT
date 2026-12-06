package com.dokit.metadata.kafka;

import com.dokit.common.constants.KafkaTopics;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.metadata.service.MetadataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "true")
public class MetadataEventConsumer {

    private final MetadataService metadataService;

    @KafkaListener(topics = KafkaTopics.DOCUMENT_UPLOADED, groupId = "metadata-service")
    public void handleUploaded(DocumentUploadedEvent event) {
        log.info("Kafka consumed DocumentUploadedEvent for document: {}", event.getDocumentId());
        metadataService.createDocument(event);
    }

    @KafkaListener(topics = KafkaTopics.DOCUMENT_PROCESSING, groupId = "metadata-service")
    public void handleProcessingStarted(DocumentProcessingStartedEvent event) {
        log.info("Kafka consumed DocumentProcessingStartedEvent for document: {}", event.getDocumentId());
        metadataService.markProcessing(event);
    }

    @KafkaListener(topics = KafkaTopics.DOCUMENT_PROCESSED, groupId = "metadata-service")
    public void handleProcessed(DocumentProcessedEvent event) {
        log.info("Kafka consumed DocumentProcessedEvent for document: {}", event.getDocumentId());
        metadataService.updateCompleted(event);
    }

    @KafkaListener(topics = KafkaTopics.DOCUMENT_FAILED, groupId = "metadata-service")
    public void handleFailed(DocumentFailedEvent event) {
        log.info("Kafka consumed DocumentFailedEvent for document: {}", event.getDocumentId());
        metadataService.updateFailed(event);
    }
}
