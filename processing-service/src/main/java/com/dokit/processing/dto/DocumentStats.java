package com.dokit.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentStats {
    private int pageCount;
    private int wordCount;
    private int characterCount;
    private int characterCountNoSpaces;
    private int lineCount;
    private int paragraphCount;
    private int sentenceCount;
    private int readingTimeMinutes;
    private String topKeywords;
    private String summary;
}
