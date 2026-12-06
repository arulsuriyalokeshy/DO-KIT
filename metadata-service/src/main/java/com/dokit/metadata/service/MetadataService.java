package com.dokit.metadata.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.dto.PagedResponse;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.ResourceNotFoundException;
import com.dokit.metadata.dto.*;
import com.dokit.metadata.entity.DocumentHistory;
import com.dokit.metadata.entity.DocumentMetadata;
import com.dokit.metadata.entity.ProcessedEvent;
import com.dokit.metadata.repository.DocumentHistoryRepository;
import com.dokit.metadata.repository.DocumentMetadataRepository;
import com.dokit.metadata.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MetadataService {

    private final DocumentMetadataRepository documentRepository;
    private final DocumentHistoryRepository historyRepository;
    private final ProcessedEventRepository processedEventRepository;

    @Transactional
    @CacheEvict(value = "documentSummary", key = "#event.userId")
    public DocumentResponse createDocument(DocumentUploadedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_UPLOADED")) {
            UUID docId = UUID.fromString(event.getDocumentId());
            return documentRepository.findById(docId).map(this::mapToResponse).orElse(null);
        }

        UUID docId = UUID.fromString(event.getDocumentId());
        DocumentMetadata metadata = DocumentMetadata.builder()
                .id(docId)
                .userId(event.getUserId())
                .fileName(event.getFileName())
                .contentType(event.getContentType())
                .fileSize(event.getFileSize())
                .status(DocumentStatus.UPLOADED)
                .storageObjectKey(event.getMinioObjectKey())
                .storageBucket(event.getMinioBucket())
                .retryCount(0)
                .createdAt(event.getUploadedAt() != null ? event.getUploadedAt() : LocalDateTime.now())
                .build();

        DocumentMetadata saved = documentRepository.save(metadata);
        recordHistory(docId, DocumentStatus.UPLOADED,
                "Document uploaded (" + event.getFileSize() + " bytes) and queued for processing");
        markEventProcessed(event.getEventId(), "DOCUMENT_UPLOADED");

        log.info("Created metadata record for document id={} user={}", docId, event.getUserId());
        return mapToResponse(saved);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "documents", key = "#event.documentId + ':' + #event.userId"),
            @CacheEvict(value = "documentSummary", key = "#event.userId")
    })
    public void markProcessing(DocumentProcessingStartedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_PROCESSING")) {
            return;
        }

        UUID docId = UUID.fromString(event.getDocumentId());
        documentRepository.findById(docId).ifPresent(doc -> {
            doc.setStatus(DocumentStatus.PROCESSING);
            doc.setErrorMessage(null);
            if (event.getRetryCount() > 0) {
                doc.setRetryCount(event.getRetryCount());
            }
            documentRepository.save(doc);
            String msg = event.getRetryCount() > 0
                    ? "Retry attempt #" + event.getRetryCount() + " started"
                    : "Text extraction and report generation started";
            recordHistory(docId, DocumentStatus.PROCESSING, msg);
        });

        markEventProcessed(event.getEventId(), "DOCUMENT_PROCESSING");
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "documents", key = "#event.documentId + ':' + #event.userId"),
            @CacheEvict(value = "documentSummary", key = "#event.userId")
    })
    public void updateCompleted(DocumentProcessedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_PROCESSED")) {
            return;
        }

        UUID docId = UUID.fromString(event.getDocumentId());
        DocumentMetadata doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", event.getDocumentId()));

        doc.setStatus(DocumentStatus.COMPLETED);
        doc.setPageCount(event.getPageCount());
        doc.setWordCount(event.getWordCount());
        doc.setCharacterCount(event.getCharacterCount());
        doc.setLineCount(event.getLineCount());
        doc.setParagraphCount(event.getParagraphCount());
        doc.setSentenceCount(event.getSentenceCount());
        doc.setReadingTimeMinutes(event.getReadingTimeMinutes());
        doc.setTopKeywords(event.getTopKeywords());
        doc.setSummary(event.getSummary());
        doc.setReportObjectKey(event.getReportObjectKey());
        doc.setExtractedTextKey(event.getExtractedTextKey());
        doc.setErrorMessage(null);
        doc.setProcessedAt(event.getProcessedAt() != null ? event.getProcessedAt() : LocalDateTime.now());

        documentRepository.save(doc);
        recordHistory(docId, DocumentStatus.COMPLETED,
                String.format("Processing completed: %d pages, %d words, PDF report generated",
                        event.getPageCount(), event.getWordCount()));
        markEventProcessed(event.getEventId(), "DOCUMENT_PROCESSED");

        log.info("Updated document id={} to COMPLETED", docId);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "documents", key = "#event.documentId + ':' + #event.userId"),
            @CacheEvict(value = "documentSummary", key = "#event.userId")
    })
    public void updateFailed(DocumentFailedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_FAILED")) {
            return;
        }

        UUID docId = UUID.fromString(event.getDocumentId());
        documentRepository.findById(docId).ifPresent(doc -> {
            doc.setStatus(DocumentStatus.FAILED);
            doc.setErrorMessage(event.getErrorMessage());
            doc.setRetryCount(event.getRetryCount());
            documentRepository.save(doc);
            recordHistory(docId, DocumentStatus.FAILED,
                    "Processing failed (attempt " + event.getRetryCount() + "): " + event.getErrorMessage());
        });

        markEventProcessed(event.getEventId(), "DOCUMENT_FAILED");
        log.warn("Updated document id={} to FAILED: {}", docId, event.getErrorMessage());
    }

    @Transactional(readOnly = true)
    public PagedResponse<DocumentResponse> getUserDocuments(
            String userId, String status, String search, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        boolean hasStatus = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status);
        boolean hasSearch = search != null && !search.isBlank();

        Page<DocumentMetadata> results;
        if (hasStatus && hasSearch) {
            results = documentRepository.findByUserIdAndStatusAndFileNameContainingIgnoreCaseOrderByCreatedAtDesc(
                    userId, status.toUpperCase(), search.trim(), pageable);
        } else if (hasStatus) {
            results = documentRepository.findByUserIdAndStatusOrderByCreatedAtDesc(
                    userId, status.toUpperCase(), pageable);
        } else if (hasSearch) {
            results = documentRepository.findByUserIdAndFileNameContainingIgnoreCaseOrderByCreatedAtDesc(
                    userId, search.trim(), pageable);
        } else {
            results = documentRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }

        return PagedResponse.<DocumentResponse>builder()
                .content(results.getContent().stream().map(this::mapToResponse).toList())
                .page(results.getNumber())
                .size(results.getSize())
                .totalElements(results.getTotalElements())
                .totalPages(results.getTotalPages())
                .last(results.isLast())
                .build();
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "documents", key = "#id.toString() + ':' + #userId")
    public DocumentResponse getDocument(UUID id, String userId) {
        DocumentMetadata doc = documentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", id));
        return mapToResponse(doc);
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocumentInternal(UUID id) {
        DocumentMetadata doc = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", id));
        return mapToResponse(doc);
    }

    @Transactional(readOnly = true)
    public DocumentStatusResponse getDocumentStatus(UUID id, String userId) {
        DocumentMetadata doc = documentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", id));
        return DocumentStatusResponse.builder()
                .id(doc.getId())
                .fileName(doc.getFileName())
                .status(doc.getStatus())
                .retryCount(doc.getRetryCount())
                .errorMessage(doc.getErrorMessage())
                .updatedAt(doc.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<DocumentHistoryResponse> getDocumentHistory(UUID id, String userId) {
        documentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", id));

        return historyRepository.findByDocumentIdOrderByCreatedAtAsc(id)
                .stream()
                .map(h -> DocumentHistoryResponse.builder()
                        .id(h.getId())
                        .documentId(h.getDocumentId())
                        .status(h.getStatus())
                        .message(h.getMessage())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "documentSummary", key = "#userId")
    public DocumentSummaryStatsResponse getSummaryStats(String userId) {
        long total = documentRepository.countByUserId(userId);
        long completed = documentRepository.countByUserIdAndStatus(userId, DocumentStatus.COMPLETED);
        long processing = documentRepository.countByUserIdAndStatus(userId, DocumentStatus.PROCESSING)
                + documentRepository.countByUserIdAndStatus(userId, DocumentStatus.UPLOADED);
        long failed = documentRepository.countByUserIdAndStatus(userId, DocumentStatus.FAILED);
        long words = documentRepository.sumWordCountByUserId(userId);

        return DocumentSummaryStatsResponse.builder()
                .totalDocuments(total)
                .completedDocuments(completed)
                .processingDocuments(processing)
                .failedDocuments(failed)
                .totalWordsAnalyzed(words)
                .build();
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "documents", key = "#id.toString() + ':' + #userId"),
            @CacheEvict(value = "documentSummary", key = "#userId")
    })
    public void deleteDocument(UUID id, String userId) {
        DocumentMetadata doc = documentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", "id", id));
        historyRepository.deleteByDocumentId(id);
        documentRepository.delete(doc);
        log.info("Deleted document id={} for user={}", id, userId);
    }

    private boolean isDuplicateEvent(String eventId, String eventType) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        if (processedEventRepository.existsById(eventId)) {
            log.info("Skipping duplicate {} eventId={}", eventType, eventId);
            return true;
        }
        return false;
    }

    private void markEventProcessed(String eventId, String eventType) {
        if (eventId != null && !eventId.isBlank()) {
            processedEventRepository.save(new ProcessedEvent(eventId, eventType, LocalDateTime.now()));
        }
    }

    private void recordHistory(UUID documentId, String status, String message) {
        historyRepository.save(DocumentHistory.builder()
                .documentId(documentId)
                .status(status)
                .message(message)
                .build());
    }

    private DocumentResponse mapToResponse(DocumentMetadata doc) {
        return DocumentResponse.builder()
                .id(doc.getId())
                .userId(doc.getUserId())
                .fileName(doc.getFileName())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .status(doc.getStatus())
                .storageObjectKey(doc.getStorageObjectKey())
                .storageBucket(doc.getStorageBucket())
                .pageCount(doc.getPageCount())
                .wordCount(doc.getWordCount())
                .characterCount(doc.getCharacterCount())
                .lineCount(doc.getLineCount())
                .paragraphCount(doc.getParagraphCount())
                .sentenceCount(doc.getSentenceCount())
                .readingTimeMinutes(doc.getReadingTimeMinutes())
                .topKeywords(doc.getTopKeywords())
                .summary(doc.getSummary())
                .reportObjectKey(doc.getReportObjectKey())
                .extractedTextKey(doc.getExtractedTextKey())
                .errorMessage(doc.getErrorMessage())
                .retryCount(doc.getRetryCount())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .processedAt(doc.getProcessedAt())
                .build();
    }
}
