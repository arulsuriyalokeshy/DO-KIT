package com.dokit.upload.service;

import com.dokit.common.constants.DocumentStatus;
import com.dokit.common.constants.FileConstants;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.common.exception.BadRequestException;
import com.dokit.upload.dto.UploadResponse;
import com.dokit.upload.event.DocumentEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileUploadService {

    private final StorageService storageService;
    private final DocumentEventPublisher eventPublisher;

    public UploadResponse uploadDocument(MultipartFile file, String userId) {
        validateFile(file);

        String originalFileName = sanitizeFileName(file.getOriginalFilename());
        String contentType = resolveContentType(file.getContentType(), originalFileName);
        String documentId = UUID.randomUUID().toString();
        String objectKey = userId + "/" + documentId + "/" + originalFileName;
        LocalDateTime now = LocalDateTime.now();

        try (InputStream inputStream = file.getInputStream()) {
            storageService.store(
                    FileConstants.DOCUMENTS_BUCKET,
                    objectKey,
                    inputStream,
                    file.getSize(),
                    contentType
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to read uploaded file stream", e);
        }

        DocumentUploadedEvent event = DocumentUploadedEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .documentId(documentId)
                .userId(userId)
                .fileName(originalFileName)
                .contentType(contentType)
                .fileSize(file.getSize())
                .minioObjectKey(objectKey)
                .minioBucket(FileConstants.DOCUMENTS_BUCKET)
                .uploadedAt(now)
                .build();

        eventPublisher.publishUploadEvent(event);
        log.info("Uploaded document id={} file='{}' size={} user={}", documentId, originalFileName, file.getSize(), userId);

        return UploadResponse.builder()
                .documentId(documentId)
                .fileName(originalFileName)
                .contentType(contentType)
                .fileSize(file.getSize())
                .status(DocumentStatus.UPLOADED)
                .storageBucket(FileConstants.DOCUMENTS_BUCKET)
                .storageObjectKey(objectKey)
                .uploadedAt(now)
                .build();
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File must not be empty");
        }
        if (file.getSize() > FileConstants.MAX_FILE_SIZE) {
            throw new BadRequestException("File size exceeds maximum limit of 10MB");
        }

        String fileName = file.getOriginalFilename();
        if (fileName == null || !fileName.contains(".")) {
            throw new BadRequestException("File must have a valid extension (pdf, docx, txt)");
        }

        String extension = getExtension(fileName);
        if (!FileConstants.ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException(
                    "Unsupported file extension '." + extension + "'. Allowed types: PDF, DOCX, TXT");
        }

        String rawContentType = file.getContentType();
        if (rawContentType != null && !rawContentType.isBlank()) {
            String baseMime = rawContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            boolean isAllowedMime = FileConstants.ALLOWED_CONTENT_TYPES.contains(baseMime)
                    || "application/octet-stream".equals(baseMime);
            if (!isAllowedMime) {
                throw new BadRequestException("Unsupported content type: " + baseMime);
            }
        }
    }

    private String resolveContentType(String providedContentType, String fileName) {
        if (providedContentType != null) {
            String base = providedContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (FileConstants.ALLOWED_CONTENT_TYPES.contains(base)) {
                return base;
            }
        }
        return switch (getExtension(fileName)) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "text/plain";
        };
    }

    private String getExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        return lastDot >= 0 ? fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT) : "";
    }

    private String sanitizeFileName(String fileName) {
        if (fileName == null) {
            return "document.txt";
        }
        String baseName = fileName.replace("\\", "/");
        int slash = baseName.lastIndexOf('/');
        if (slash >= 0) {
            baseName = baseName.substring(slash + 1);
        }
        return baseName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
