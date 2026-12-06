package com.dokit.processing.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TextExtractionServiceTest {

    private TextExtractionService service;

    @BeforeEach
    void setUp() {
        service = new TextExtractionService();
    }

    @Test
    void extract_plainText_shouldReturnTextAndPageCount() {
        String content = "DOKit processes documents asynchronously using Kafka and Spring Boot.";
        TextExtractionService.ExtractionResult result = service.extract(
                new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)),
                "text/plain",
                "sample.txt");

        assertEquals(content, result.text());
        assertEquals(1, result.pageCount());
    }

    @Test
    void extract_pdfDocument_shouldExtractTextAndExactPageCount() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int p = 1; p <= 2; p++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText("DOKit Page " + p + " Document Content");
                    cs.endText();
                }
            }
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        TextExtractionService.ExtractionResult result = service.extract(
                new ByteArrayInputStream(pdfBytes),
                "application/pdf",
                "two-pages.pdf");

        assertEquals(2, result.pageCount());
        assertTrue(result.text().contains("DOKit Page 1"));
        assertTrue(result.text().contains("DOKit Page 2"));
    }
}
