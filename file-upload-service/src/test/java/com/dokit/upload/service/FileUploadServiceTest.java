package com.dokit.upload.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.constants.FileConstants;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.BadRequestException;
import com.dokit.upload.dto.UploadResponse;
import com.dokit.upload.event.DocumentEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileUploadServiceTest {

    @Mock
    private StorageService storageService;

    @Mock
    private DocumentEventPublisher eventPublisher;

    @InjectMocks
    private FileUploadService fileUploadService;

    @Test
    void uploadDocument_validTxtFile_shouldStoreAndPublishEvent() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.txt", "text/plain",
                "Hello DOKit document intelligence".getBytes(StandardCharsets.UTF_8));

        when(storageService.store(eq(FileConstants.DOCUMENTS_BUCKET), anyString(), any(), anyLong(), eq("text/plain")))
                .thenReturn("user-1/doc-id/notes.txt");

        UploadResponse response = fileUploadService.uploadDocument(file, "user-1");

        assertNotNull(response.getDocumentId());
        assertEquals("notes.txt", response.getFileName());
        assertEquals("text/plain", response.getContentType());
        assertEquals(DocumentStatus.UPLOADED, response.getStatus());

        ArgumentCaptor<DocumentUploadedEvent> captor = ArgumentCaptor.forClass(DocumentUploadedEvent.class);
        verify(eventPublisher).publishUploadEvent(captor.capture());
        assertEquals("user-1", captor.getValue().getUserId());
        assertEquals(response.getDocumentId(), captor.getValue().getDocumentId());
    }

    @Test
    void uploadDocument_emptyFile_shouldThrowBadRequest() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        assertThrows(BadRequestException.class, () -> fileUploadService.uploadDocument(emptyFile, "user-1"));
        verifyNoInteractions(storageService, eventPublisher);
    }

    @Test
    void uploadDocument_unsupportedExtension_shouldThrowBadRequest() {
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", new byte[]{1, 2, 3});
        assertThrows(BadRequestException.class, () -> fileUploadService.uploadDocument(exeFile, "user-1"));
        verifyNoInteractions(storageService, eventPublisher);
    }

    @Test
    void uploadDocument_oversizedFile_shouldThrowBadRequest() {
        byte[] huge = new byte[(int) FileConstants.MAX_FILE_SIZE + 1];
        MockMultipartFile bigFile = new MockMultipartFile("file", "huge.pdf", "application/pdf", huge);
        assertThrows(BadRequestException.class, () -> fileUploadService.uploadDocument(bigFile, "user-1"));
        verifyNoInteractions(storageService, eventPublisher);
    }
}
