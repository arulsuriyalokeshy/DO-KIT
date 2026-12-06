package com.dokit.upload.controller;

import com.dokit.common.constants.SecurityHeaders;
import com.dokit.common.dto.ApiResponse;
import com.dokit.upload.dto.UploadResponse;
import com.dokit.upload.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class FileUploadController {

    private final FileUploadService fileUploadService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UploadResponse>> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {

        UploadResponse response = fileUploadService.uploadDocument(file, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Document uploaded successfully", response));
    }
}
