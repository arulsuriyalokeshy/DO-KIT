package com.dokit.metadata.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentHistoryResponse {

    private UUID id;
    private UUID documentId;
    private String status;
    private String message;
    private LocalDateTime createdAt;
}
