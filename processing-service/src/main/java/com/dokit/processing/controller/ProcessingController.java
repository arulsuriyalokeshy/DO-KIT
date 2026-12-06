package com.dokit.processing.controller;

import com.dokit.common.constants.SecurityHeaders;
import com.dokit.common.dto.ApiResponse;
import com.dokit.common.event.DocumentUploadedEvent;
import com.dokit.processing.dto.ProcessingResult;
import com.dokit.processing.service.DocumentProcessingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ProcessingController {

    private final DocumentProcessingService processingService;

    @GetMapping({"/api/processing/{documentId}/report", "/api/documents/{documentId}/report"})
    public ResponseEntity<byte[]> downloadReport(
            @PathVariable String documentId,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        byte[] pdfBytes = processingService.getReportBytes(documentId, userId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("dokit-report-" + documentId + ".pdf")
                .build());
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }

    @GetMapping({"/api/processing/{documentId}/text", "/api/documents/{documentId}/text"})
    public ResponseEntity<ApiResponse<String>> getExtractedText(
            @PathVariable String documentId,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        String text = processingService.getExtractedText(documentId, userId);
        return ResponseEntity.ok(ApiResponse.success(text));
    }

    @PostMapping({"/api/processing/{documentId}/retry", "/api/documents/{documentId}/retry"})
    public ResponseEntity<ApiResponse<ProcessingResult>> retryProcessing(
            @PathVariable String documentId,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        ProcessingResult result = processingService.retryDocument(documentId, userId);
        return ResponseEntity.accepted()
                .body(ApiResponse.success("Document reprocessing queued", result));
    }

    @PostMapping("/api/processing/process")
    public ResponseEntity<ApiResponse<ProcessingResult>> processSync(@RequestBody DocumentUploadedEvent event) {
        ProcessingResult result = processingService.processDocument(event);
        return ResponseEntity.ok(ApiResponse.success("Document processed", result));
    }

    @PostMapping("/api/processing/internal/events/uploaded")
    public ResponseEntity<ApiResponse<Void>> onDocumentUploaded(@RequestBody DocumentUploadedEvent event) {
        processingService.processAsync(event, 0);
        return ResponseEntity.accepted().body(ApiResponse.success("Processing started", null));
    }
}
