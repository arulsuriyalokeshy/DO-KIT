package com.dokit.processing.service;

import com.dokit.processing.dto.DocumentStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DocumentStatsServiceTest {

    private DocumentStatsService statsService;

    @BeforeEach
    void setUp() {
        statsService = new DocumentStatsService();
    }

    @Test
    void calculateStats_shouldComputeCountsKeywordsAndSummary() {
        String text = "Spring Boot microservices power the DOKit document intelligence platform.\n"
                + "Kafka handles asynchronous event streaming across services reliably.\n\n"
                + "Microservices architecture enables independent scaling of document extraction and reporting.";

        DocumentStats stats = statsService.calculateStats(text, 2);

        assertEquals(2, stats.getPageCount());
        assertEquals(27, stats.getWordCount());
        assertEquals(2, stats.getParagraphCount());
        assertEquals(3, stats.getSentenceCount());
        assertTrue(stats.getLineCount() >= 3);
        assertTrue(stats.getTopKeywords().contains("microservices") || stats.getTopKeywords().contains("document"));
        assertFalse(stats.getSummary().isBlank());
    }

    @Test
    void calculateStats_blankText_shouldReturnZeroCountsSafely() {
        DocumentStats stats = statsService.calculateStats("   ", 1);

        assertEquals(0, stats.getWordCount());
        assertEquals(1, stats.getPageCount());
        assertNotNull(stats.getSummary());
    }
}
