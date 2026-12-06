package com.dokit.upload.event;

import com.dokit.common.constants.KafkaTopics;
import com.dokit.common.event.DocumentUploadedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "spring.kafka.enabled", havingValue = "true")
public class KafkaDocumentEventPublisher implements DocumentEventPublisher {

    private final KafkaTemplate<String, DocumentUploadedEvent> kafkaTemplate;

    @Override
    public void publishUploadEvent(DocumentUploadedEvent event) {
        log.info("Publishing DocumentUploadedEvent to Kafka topic '{}': documentId={}",
                KafkaTopics.DOCUMENT_UPLOADED, event.getDocumentId());
        kafkaTemplate.send(KafkaTopics.DOCUMENT_UPLOADED, event.getDocumentId(), event);
    }
}
