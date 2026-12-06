package com.dokit.metadata.controller;

import com.dokit.common.constants.SecurityHeaders;
import com.dokit.common.dto.ApiResponse;
import com.dokit.common.dto.PagedResponse;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.metadata.dto.*;
import com.dokit.metadata.service.MetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class MetadataController {

    private final MetadataService metadataService;

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<DocumentResponse>>> getUserDocuments(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PagedResponse<DocumentResponse> documents =
                metadataService.getUserDocuments(userId, status, search, page, size);
        return ResponseEntity.ok(ApiResponse.success(documents));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DocumentSummaryStatsResponse>> getSummaryStats(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(metadataService.getSummaryStats(userId)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DocumentResponse>> getDocument(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(metadataService.getDocument(id, userId)));
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<ApiResponse<DocumentStatusResponse>> getDocumentStatus(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(metadataService.getDocumentStatus(id, userId)));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<DocumentHistoryResponse>>> getDocumentHistory(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(metadataService.getDocumentHistory(id, userId)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        metadataService.deleteDocument(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Document deleted successfully", null));
    }

    // ─── Internal inter-service endpoints (used by REST event dispatch & retry lookup) ───

    @GetMapping("/internal/{id}")
    public ResponseEntity<ApiResponse<DocumentResponse>> getDocumentInternal(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(metadataService.getDocumentInternal(id)));
    }

    @PostMapping("/internal/events/uploaded")
    public ResponseEntity<ApiResponse<DocumentResponse>> onDocumentUploaded(
            @RequestBody DocumentUploadedEvent event) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(metadataService.createDocument(event)));
    }

    @PostMapping("/internal/events/processing")
    public ResponseEntity<ApiResponse<Void>> onDocumentProcessing(
            @RequestBody DocumentProcessingStartedEvent event) {
        metadataService.markProcessing(event);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/internal/events/processed")
    public ResponseEntity<ApiResponse<Void>> onDocumentProcessed(
            @RequestBody DocumentProcessedEvent event) {
        metadataService.updateCompleted(event);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/internal/events/failed")
    public ResponseEntity<ApiResponse<Void>> onDocumentFailed(
            @RequestBody DocumentFailedEvent event) {
        metadataService.updateFailed(event);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
