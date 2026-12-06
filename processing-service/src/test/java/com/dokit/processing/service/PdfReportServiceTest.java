package com.dokit.processing.service;

import com.dokit.processing.dto.DocumentStats;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PdfReportServiceTest {

    @Test
    void generateReport_shouldProduceValidReadablePdf() throws Exception {
        PdfReportService service = new PdfReportService();
        DocumentStats stats = DocumentStats.builder()
                .pageCount(1)
                .wordCount(15)
                .characterCount(100)
                .characterCountNoSpaces(85)
                .lineCount(3)
                .paragraphCount(1)
                .sentenceCount(2)
                .readingTimeMinutes(1)
                .topKeywords("dokit, java, spring")
                .summary("DOKit summary text.")
                .build();

        byte[] pdfBytes = service.generateReport("doc-123", "sample.txt", "Hello world.\tTab handled!", stats);

        assertTrue(pdfBytes.length > 500);
        try (PDDocument loaded = Loader.loadPDF(pdfBytes)) {
            assertTrue(loaded.getNumberOfPages() >= 1);
        }
    }
}
