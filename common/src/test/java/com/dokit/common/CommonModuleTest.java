package com.dokit.common;

import com.dokit.common.dto.ApiResponse;
import com.dokit.common.dto.PagedResponse;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for common DTOs, events, and exceptions.
 */
class CommonModuleTest {

    @Test
    void apiResponse_success_shouldSetFieldsCorrectly() {
        ApiResponse<String> response = ApiResponse.success("Test data");

        assertTrue(response.isSuccess());
        assertEquals("Test data", response.getData());
        assertEquals("Request processed successfully", response.getMessage());
        assertNull(response.getError());
        assertNotNull(response.getTimestamp());
    }

    @Test
    void apiResponse_successWithMessage_shouldUseCustomMessage() {
        ApiResponse<Integer> response = ApiResponse.success("Custom message", 42);

        assertTrue(response.isSuccess());
        assertEquals(42, response.getData());
        assertEquals("Custom message", response.getMessage());
    }

    @Test
    void apiResponse_error_shouldSetErrorMessage() {
        ApiResponse<Void> response = ApiResponse.error("Something went wrong");

        assertFalse(response.isSuccess());
        assertEquals("Something went wrong", response.getError());
        assertNull(response.getData());
    }

    @Test
    void pagedResponse_shouldHoldPaginationInfo() {
        PagedResponse<String> paged = PagedResponse.<String>builder()
                .content(List.of("a", "b", "c"))
                .page(0)
                .size(10)
                .totalElements(3)
                .totalPages(1)
                .last(true)
                .build();

        assertEquals(3, paged.getContent().size());
        assertEquals(0, paged.getPage());
        assertTrue(paged.isLast());
    }

    @Test
    void documentUploadedEvent_shouldBuildCorrectly() {
        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId("evt-001")
                .documentId("doc-001")
                .userId("user-001")
                .fileName("test.pdf")
                .contentType("application/pdf")
                .fileSize(1024)
                .minioObjectKey("documents/doc-001/test.pdf")
                .minioBucket("documents")
                .uploadedAt(LocalDateTime.now())
                .build();

        assertEquals("evt-001", event.getEventId());
        assertEquals("doc-001", event.getDocumentId());
        assertEquals("application/pdf", event.getContentType());
    }

    @Test
    void resourceNotFoundException_withFields_shouldFormatMessage() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Document", "id", "doc-123");

        assertEquals("Document not found with id: 'doc-123'", ex.getMessage());
    }
}

