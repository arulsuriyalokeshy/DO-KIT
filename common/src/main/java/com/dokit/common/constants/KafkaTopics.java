package com.dokit.common.constants;

/**
 * Kafka topic names shared across all microservices.
 * Centralizing topic names prevents typos and makes refactoring easy.
 */
public final class KafkaTopics {

    private KafkaTopics() {
        // Utility class — prevent instantiation
    }

    public static final String DOCUMENT_UPLOADED = "document.uploaded";
    public static final String DOCUMENT_PROCESSING = "document.processing";
    public static final String DOCUMENT_PROCESSED = "document.processed";
    public static final String DOCUMENT_FAILED = "document.failed";
}
