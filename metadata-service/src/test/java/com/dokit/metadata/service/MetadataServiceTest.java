package com.dokit.metadata.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.ResourceNotFoundException;
import com.dokit.metadata.dto.DocumentResponse;
import com.dokit.metadata.entity.DocumentHistory;
import com.dokit.metadata.entity.DocumentMetadata;
import com.dokit.metadata.entity.ProcessedEvent;
import com.dokit.metadata.repository.DocumentHistoryRepository;
import com.dokit.metadata.repository.DocumentMetadataRepository;
import com.dokit.metadata.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MetadataServiceTest {

    @Mock
    private DocumentMetadataRepository documentRepository;
    @Mock
    private DocumentHistoryRepository historyRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private MetadataService metadataService;

    private UUID docId;
    private DocumentMetadata sampleDoc;

    @BeforeEach
    void setUp() {
        docId = UUID.randomUUID();
        sampleDoc = DocumentMetadata.builder()
                .id(docId)
                .userId("user-1")
                .fileName("report.pdf")
                .contentType("application/pdf")
                .fileSize(2048L)
                .status(DocumentStatus.UPLOADED)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createDocument_shouldSaveMetadataAndHistory() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-1")
                .documentId(docId.toString())
                .userId("user-1")
                .fileName("report.pdf")
                .contentType("application/pdf")
                .fileSize(2048L)
                .minioObjectKey("user-1/" + docId + "/report.pdf")
                .minioBucket("documents")
                .uploadedAt(LocalDateTime.now())
                .build();

        when(processedEventRepository.existsById("evt-1")).thenReturn(false);
        when(documentRepository.save(any(DocumentMetadata.class))).thenReturn(sampleDoc);

        DocumentResponse res = metadataService.createDocument(event);

        assertEquals(docId, res.getId());
        assertEquals(DocumentStatus.UPLOADED, res.getStatus());
        verify(historyRepository).save(any(DocumentHistory.class));
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void createDocument_duplicateEvent_shouldBeSkipped() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-dup")
                .documentId(docId.toString())
                .userId("user-1")
                .build();

        when(processedEventRepository.existsById("evt-dup")).thenReturn(true);
        when(documentRepository.findById(docId)).thenReturn(Optional.of(sampleDoc));

        DocumentResponse res = metadataService.createDocument(event);

        assertNotNull(res);
        verify(documentRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    void updateCompleted_shouldUpdateStatsAndStatus() {
        DocumentProcessedEvent event = DocumentProcessedEvent.builder()
                .eventId("evt-proc-1")
                .documentId(docId.toString())
                .userId("user-1")
                .pageCount(4)
                .wordCount(500)
                .characterCount(3000)
                .lineCount(40)
                .paragraphCount(8)
                .sentenceCount(25)
                .readingTimeMinutes(3)
                .topKeywords("cloud, java, spring")
                .summary("Sample summary.")
                .reportObjectKey("reports/" + docId + ".pdf")
                .build();

        when(processedEventRepository.existsById("evt-proc-1")).thenReturn(false);
        when(documentRepository.findById(docId)).thenReturn(Optional.of(sampleDoc));

        metadataService.updateCompleted(event);

        assertEquals(DocumentStatus.COMPLETED, sampleDoc.getStatus());
        assertEquals(500, sampleDoc.getWordCount());
        assertEquals("cloud, java, spring", sampleDoc.getTopKeywords());
        verify(documentRepository).save(sampleDoc);
        verify(historyRepository).save(any(DocumentHistory.class));
    }

    @Test
    void updateFailed_shouldSetErrorAndRetryCount() {
        DocumentFailedEvent event = DocumentFailedEvent.builder()
                .eventId("evt-fail-1")
                .documentId(docId.toString())
                .userId("user-1")
                .errorMessage("Corrupted PDF")
                .retryCount(3)
                .build();

        when(processedEventRepository.existsById("evt-fail-1")).thenReturn(false);
        when(documentRepository.findById(docId)).thenReturn(Optional.of(sampleDoc));

        metadataService.updateFailed(event);

        assertEquals(DocumentStatus.FAILED, sampleDoc.getStatus());
        assertEquals("Corrupted PDF", sampleDoc.getErrorMessage());
        assertEquals(3, sampleDoc.getRetryCount());
    }

    @Test
    void getDocument_wrongUser_shouldThrowNotFound() {
        when(documentRepository.findByIdAndUserId(docId, "other-user")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> metadataService.getDocument(docId, "other-user"));
    }
}
