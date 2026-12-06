package com.dokit.processing.kafka;

import com.dokit.common.constants.KafkaTopics;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.processing.service.DocumentProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "true")
public class ProcessingEventConsumer {

    private final DocumentProcessingService processingService;

    @KafkaListener(topics = KafkaTopics.DOCUMENT_UPLOADED, groupId = "processing-service")
    public void handleDocumentUploaded(DocumentUploadedEvent event) {
        log.info("Kafka consumed DocumentUploadedEvent for document: {}", event.getDocumentId());
        processingService.processDocument(event);
    }
}
