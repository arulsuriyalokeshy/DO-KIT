package com.dokit.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingResult {
    private String documentId;
    private int wordCount;
    private int characterCount;
    private int pageCount;
    private int lineCount;
    private int paragraphCount;
    private int sentenceCount;
    private int readingTimeMinutes;
    private String topKeywords;
    private String summary;
    private String reportKey;
    private String extractedTextKey;
    private String status;
}
