package com.dokit.processing.event;

import com.dokit.common.constants.KafkaTopics;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "true")
public class KafkaProcessingEventDispatcher implements ProcessingEventDispatcher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void dispatchProcessingStarted(DocumentProcessingStartedEvent event) {
        log.info("Publishing DocumentProcessingStartedEvent to Kafka for document: {}", event.getDocumentId());
        kafkaTemplate.send(KafkaTopics.DOCUMENT_PROCESSING, event.getDocumentId(), event);
    }

    @Override
    public void dispatchProcessed(DocumentProcessedEvent event) {
        log.info("Publishing DocumentProcessedEvent to Kafka for document: {}", event.getDocumentId());
        kafkaTemplate.send(KafkaTopics.DOCUMENT_PROCESSED, event.getDocumentId(), event);
    }

    @Override
    public void dispatchFailed(DocumentFailedEvent event) {
        log.info("Publishing DocumentFailedEvent to Kafka for document: {}", event.getDocumentId());
        kafkaTemplate.send(KafkaTopics.DOCUMENT_FAILED, event.getDocumentId(), event);
    }
}
