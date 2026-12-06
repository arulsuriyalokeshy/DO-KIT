package com.dokit.processing.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.constants.FileConstants;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.processing.dto.DocumentStats;
import com.dokit.processing.dto.ProcessingResult;
import com.dokit.processing.event.ProcessingEventDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentProcessingServiceTest {

    @Mock
    private StorageService storageService;
    @Mock
    private TextExtractionService textExtractionService;
    @Mock
    private DocumentStatsService documentStatsService;
    @Mock
    private PdfReportService pdfReportService;
    @Mock
    private ProcessingEventDispatcher eventDispatcher;
    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private DocumentProcessingService processingService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(processingService, "maxRetries", 3);
        ReflectionTestUtils.setField(processingService, "retryDelayMs", 0L);
    }

    @Test
    void processDocument_success_shouldStoreArtifactsAndDispatchProcessedEvent() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-100")
                .documentId("doc-100")
                .userId("user-1")
                .fileName("notes.txt")
                .contentType("text/plain")
                .minioObjectKey("user-1/doc-100/notes.txt")
                .minioBucket(FileConstants.DOCUMENTS_BUCKET)
                .build();

        when(storageService.retrieve(FileConstants.DOCUMENTS_BUCKET, "user-1/doc-100/notes.txt"))
                .thenReturn(new ByteArrayInputStream("hello world".getBytes(StandardCharsets.UTF_8)));
        when(textExtractionService.extract(any(), eq("text/plain"), eq("notes.txt")))
                .thenReturn(new TextExtractionService.ExtractionResult("hello world", 1));
        when(documentStatsService.calculateStats("hello world", 1))
                .thenReturn(DocumentStats.builder().pageCount(1).wordCount(2).characterCount(11).build());
        when(pdfReportService.generateReport(eq("doc-100"), eq("notes.txt"), eq("hello world"), any()))
                .thenReturn(new byte[]{1, 2, 3});

        ProcessingResult result = processingService.processDocument(event);

        assertEquals(DocumentStatus.COMPLETED, result.getStatus());
        verify(storageService, times(2)).store(eq(FileConstants.REPORTS_BUCKET), anyString(), any(), anyLong(), anyString());
        verify(eventDispatcher).dispatchProcessed(any(DocumentProcessedEvent.class));
    }

    @Test
    void processDocument_duplicateEvent_shouldSkip() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-dup-1")
                .documentId("doc-101")
                .userId("user-1")
                .fileName("notes.txt")
                .minioObjectKey("k")
                .build();

        when(storageService.retrieve(anyString(), anyString()))
                .thenReturn(new ByteArrayInputStream("hi".getBytes(StandardCharsets.UTF_8)));
        when(textExtractionService.extract(any(), any(), any()))
                .thenReturn(new TextExtractionService.ExtractionResult("hi", 1));
        when(documentStatsService.calculateStats(anyString(), anyInt()))
                .thenReturn(DocumentStats.builder().pageCount(1).wordCount(1).build());
        when(pdfReportService.generateReport(any(), any(), any(), any())).thenReturn(new byte[]{1});

        processingService.processDocument(event);
        ProcessingResult duplicate = processingService.processDocument(event);

        assertEquals("DUPLICATE_SKIPPED", duplicate.getStatus());
        verify(eventDispatcher, times(1)).dispatchProcessed(any());
    }

    @Test
    void processDocument_persistentFailure_shouldRetryAndDispatchFailedEvent() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-fail-1")
                .documentId("doc-fail")
                .userId("user-1")
                .fileName("broken.pdf")
                .minioObjectKey("broken")
                .build();

        when(storageService.retrieve(anyString(), anyString()))
                .thenThrow(new RuntimeException("Storage unavailable"));

        ProcessingResult result = processingService.processDocument(event);

        assertEquals(DocumentStatus.FAILED, result.getStatus());
        verify(storageService, times(3)).retrieve(anyString(), anyString());
        verify(eventDispatcher).dispatchFailed(any(DocumentFailedEvent.class));
    }
}
