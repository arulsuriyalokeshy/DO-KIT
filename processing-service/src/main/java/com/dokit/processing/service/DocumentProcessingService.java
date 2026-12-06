package com.dokit.processing.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.constants.FileConstants;
import com.dokit.common.dto.ApiResponse;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.ResourceNotFoundException;
import com.dokit.processing.dto.DocumentMetadataSnapshot;
import com.dokit.processing.dto.DocumentStats;
import com.dokit.processing.dto.ProcessingResult;
import com.dokit.processing.event.ProcessingEventDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentProcessingService {

    private final StorageService storageService;
    private final TextExtractionService textExtractionService;
    private final DocumentStatsService documentStatsService;
    private final PdfReportService pdfReportService;
    private final ProcessingEventDispatcher eventDispatcher;
    private final RestTemplate restTemplate;

    @Value("${dokit.processing.max-retries:3}")
    private int maxRetries;

    @Value("${dokit.processing.retry-delay-ms:500}")
    private long retryDelayMs;

    @Value("${dokit.services.metadata-url:http://localhost:8083}")
    private String metadataServiceUrl;

    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    @Async("processingTaskExecutor")
    public void processAsync(DocumentUploadedEvent event, int initialRetryCount) {
        processDocument(event, initialRetryCount);
    }

    public ProcessingResult processDocument(DocumentUploadedEvent event) {
        return processDocument(event, 0);
    }

    public ProcessingResult processDocument(DocumentUploadedEvent event, int initialRetryCount) {
        if (event.getEventId() != null && !processedEventIds.add(event.getEventId())) {
            log.info("Skipping duplicate upload eventId={} for document={}",
                    event.getEventId(), event.getDocumentId());
            return ProcessingResult.builder()
                    .documentId(event.getDocumentId())
                    .status("DUPLICATE_SKIPPED")
                    .build();
        }
        if (processedEventIds.size() > 10_000) {
            processedEventIds.clear();
        }

        eventDispatcher.dispatchProcessingStarted(DocumentProcessingStartedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .documentId(event.getDocumentId())
                .userId(event.getUserId())
                .fileName(event.getFileName())
                .retryCount(initialRetryCount)
                .startedAt(LocalDateTime.now())
                .build());

        Exception lastException = null;
        int attempts = Math.max(1, maxRetries);

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return executePipeline(event);
            } catch (Exception ex) {
                lastException = ex;
                log.warn("Processing attempt {}/{} failed for document {}: {}",
                        attempt, attempts, event.getDocumentId(), ex.getMessage());
                if (attempt < attempts && retryDelayMs > 0) {
                    try {
                        Thread.sleep(retryDelayMs * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        String errorMsg = lastException != null ? lastException.getMessage() : "Unknown processing error";
        eventDispatcher.dispatchFailed(DocumentFailedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .documentId(event.getDocumentId())
                .userId(event.getUserId())
                .fileName(event.getFileName())
                .errorMessage(errorMsg)
                .retryCount(initialRetryCount + attempts)
                .failedAt(LocalDateTime.now())
                .build());

        return ProcessingResult.builder()
                .documentId(event.getDocumentId())
                .status(DocumentStatus.FAILED)
                .build();
    }

    private ProcessingResult executePipeline(DocumentUploadedEvent event) throws Exception {
        String bucket = event.getMinioBucket() != null ? event.getMinioBucket() : FileConstants.DOCUMENTS_BUCKET;

        TextExtractionService.ExtractionResult extraction;
        try (InputStream sourceStream = storageService.retrieve(bucket, event.getMinioObjectKey())) {
            extraction = textExtractionService.extract(sourceStream, event.getContentType(), event.getFileName());
        }

        DocumentStats stats = documentStatsService.calculateStats(extraction.text(), extraction.pageCount());

        byte[] reportPdf = pdfReportService.generateReport(
                event.getDocumentId(), event.getFileName(), extraction.text(), stats);

        String reportKey = event.getUserId() + "/" + event.getDocumentId() + "/report.pdf";
        storageService.store(
                FileConstants.REPORTS_BUCKET,
                reportKey,
                new ByteArrayInputStream(reportPdf),
                reportPdf.length,
                "application/pdf");

        byte[] textBytes = extraction.text().getBytes(StandardCharsets.UTF_8);
        String textKey = event.getUserId() + "/" + event.getDocumentId() + "/extracted.txt";
        storageService.store(
                FileConstants.REPORTS_BUCKET,
                textKey,
                new ByteArrayInputStream(textBytes),
                textBytes.length,
                "text/plain");

        DocumentProcessedEvent processedEvent = DocumentProcessedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .documentId(event.getDocumentId())
                .userId(event.getUserId())
                .fileName(event.getFileName())
                .pageCount(stats.getPageCount())
                .wordCount(stats.getWordCount())
                .characterCount(stats.getCharacterCount())
                .lineCount(stats.getLineCount())
                .paragraphCount(stats.getParagraphCount())
                .sentenceCount(stats.getSentenceCount())
                .readingTimeMinutes(stats.getReadingTimeMinutes())
                .topKeywords(stats.getTopKeywords())
                .summary(stats.getSummary())
                .reportObjectKey(reportKey)
                .extractedTextKey(textKey)
                .processedAt(LocalDateTime.now())
                .build();

        eventDispatcher.dispatchProcessed(processedEvent);
        log.info("Successfully processed document id={} words={} pages={}",
                event.getDocumentId(), stats.getWordCount(), stats.getPageCount());

        return ProcessingResult.builder()
                .documentId(event.getDocumentId())
                .wordCount(stats.getWordCount())
                .characterCount(stats.getCharacterCount())
                .pageCount(stats.getPageCount())
                .lineCount(stats.getLineCount())
                .paragraphCount(stats.getParagraphCount())
                .sentenceCount(stats.getSentenceCount())
                .readingTimeMinutes(stats.getReadingTimeMinutes())
                .topKeywords(stats.getTopKeywords())
                .summary(stats.getSummary())
                .reportKey(reportKey)
                .extractedTextKey(textKey)
                .status(DocumentStatus.COMPLETED)
                .build();
    }

    public byte[] getReportBytes(String documentId, String userId) {
        String key = resolveArtifactKey(documentId, userId, true);
        try (InputStream in = storageService.retrieve(FileConstants.REPORTS_BUCKET, key)) {
            return in.readAllBytes();
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to read PDF report for document " + documentId, e);
        }
    }

    public String getExtractedText(String documentId, String userId) {
        String key = resolveArtifactKey(documentId, userId, false);
        try (InputStream in = storageService.retrieve(FileConstants.REPORTS_BUCKET, key)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to read extracted text for document " + documentId, e);
        }
    }

    public ProcessingResult retryDocument(String documentId, String userId) {
        DocumentMetadataSnapshot metadata = fetchMetadata(documentId);
        if (metadata == null) {
            throw new ResourceNotFoundException("Document", "id", documentId);
        }
        if (userId != null && !userId.isBlank() && !"anonymous".equals(userId)
                && !userId.equals(metadata.getUserId())) {
            throw new ResourceNotFoundException("Document", "id", documentId);
        }

        DocumentUploadedEvent retryEvent = DocumentUploadedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .documentId(metadata.getId())
                .userId(metadata.getUserId())
                .fileName(metadata.getFileName())
                .contentType(metadata.getContentType())
                .fileSize(metadata.getFileSize())
                .minioObjectKey(metadata.getStorageObjectKey())
                .minioBucket(metadata.getStorageBucket() != null
                        ? metadata.getStorageBucket()
                        : FileConstants.DOCUMENTS_BUCKET)
                .uploadedAt(LocalDateTime.now())
                .build();

        processAsync(retryEvent, metadata.getRetryCount() + 1);

        return ProcessingResult.builder()
                .documentId(documentId)
                .status(DocumentStatus.PROCESSING)
                .build();
    }

    private String resolveArtifactKey(String documentId, String userId, boolean isReport) {
        String suffix = isReport ? "/report.pdf" : "/extracted.txt";
        if (userId != null && !userId.isBlank() && !"anonymous".equals(userId)) {
            String directKey = userId + "/" + documentId + suffix;
            if (storageService.exists(FileConstants.REPORTS_BUCKET, directKey)) {
                return directKey;
            }
        }
        DocumentMetadataSnapshot meta = fetchMetadata(documentId);
        if (meta != null) {
            String metaKey = isReport ? meta.getReportObjectKey() : meta.getExtractedTextKey();
            if (metaKey != null && !metaKey.isBlank()) {
                return metaKey;
            }
            return meta.getUserId() + "/" + documentId + suffix;
        }
        throw new ResourceNotFoundException("Report artifact not found for document: " + documentId);
    }

    private DocumentMetadataSnapshot fetchMetadata(String documentId) {
        try {
            String url = metadataServiceUrl + "/api/documents/internal/" + documentId;
            ResponseEntity<ApiResponse<DocumentMetadataSnapshot>> resp = restTemplate.exchange(
                    url, HttpMethod.GET, null,
                    new ParameterizedTypeReference<>() {});
            return resp.getBody() != null ? resp.getBody().getData() : null;
        } catch (Exception e) {
            log.warn("Could not fetch metadata for document {}: {}", documentId, e.getMessage());
            return null;
        }
    }
}
