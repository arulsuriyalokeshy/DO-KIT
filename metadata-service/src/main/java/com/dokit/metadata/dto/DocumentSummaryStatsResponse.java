package com.dokit.metadata.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentSummaryStatsResponse {

    private long totalDocuments;
    private long completedDocuments;
    private long processingDocuments;
    private long failedDocuments;
    private long totalWordsAnalyzed;
}
