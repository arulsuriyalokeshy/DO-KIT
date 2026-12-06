package com.dokit.processing.service;

import com.dokit.processing.dto.DocumentStats;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class PdfReportService {

    private static final float MARGIN = 50f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final int PREVIEW_CHAR_LIMIT = 2500;

    public byte[] generateReport(String documentId, String fileName, String extractedText, DocumentStats stats) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            PageWriter writer = new PageWriter(document, fontBold, fontRegular);

            // Header banner
            writer.drawBanner("DOKit - Document Intelligence Report");

            // Document metadata
            writer.drawSectionHeader("Document Overview");
            writer.drawKeyValue("Document ID", documentId);
            writer.drawKeyValue("File Name", safeText(fileName));
            writer.drawKeyValue("Generated At",
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            writer.spacer(10);

            // Statistics section
            writer.drawSectionHeader("Extracted Statistics");
            writer.drawKeyValue("Page Count", String.valueOf(stats.getPageCount()));
            writer.drawKeyValue("Word Count", String.valueOf(stats.getWordCount()));
            writer.drawKeyValue("Character Count", String.valueOf(stats.getCharacterCount()));
            writer.drawKeyValue("Characters (No Spaces)", String.valueOf(stats.getCharacterCountNoSpaces()));
            writer.drawKeyValue("Line Count", String.valueOf(stats.getLineCount()));
            writer.drawKeyValue("Paragraph Count", String.valueOf(stats.getParagraphCount()));
            writer.drawKeyValue("Sentence Count", String.valueOf(stats.getSentenceCount()));
            writer.drawKeyValue("Est. Reading Time", stats.getReadingTimeMinutes() + " min");
            writer.spacer(10);

            // Intelligence insights
            writer.drawSectionHeader("Document Intelligence Insights");
            String keywords = (stats.getTopKeywords() == null || stats.getTopKeywords().isBlank())
                    ? "N/A"
                    : stats.getTopKeywords();
            writer.drawWrappedText("Top Keywords: " + safeText(keywords), 10.5f, true);
            writer.spacer(6);
            writer.drawWrappedText("Summary: " + safeText(stats.getSummary()), 10.5f, false);
            writer.spacer(10);

            // Extracted Text Preview
            writer.drawSectionHeader("Extracted Text Preview");
            String preview = extractedText == null ? "" : extractedText.trim();
            if (preview.length() > PREVIEW_CHAR_LIMIT) {
                preview = preview.substring(0, PREVIEW_CHAR_LIMIT) + "\n\n[... truncated for report preview ...]";
            }
            if (preview.isBlank()) {
                preview = "(No extractable text found)";
            }
            for (String paragraph : preview.split("\\R")) {
                if (paragraph.isBlank()) {
                    writer.spacer(6);
                } else {
                    writer.drawWrappedText(safeText(paragraph), 9.5f, false);
                }
            }

            writer.close();
            document.save(out);
            byte[] pdfBytes = out.toByteArray();
            log.info("Generated PDF report ({} bytes) for document id={}", pdfBytes.length, documentId);
            return pdfBytes;
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate PDF report for document " + documentId, e);
        }
    }

    /**
     * Strips non-WinAnsi / control characters so PDFBox Type1 Helvetica never throws encoding errors.
     */
    private String safeText(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (char c : input.toCharArray()) {
            if (c >= 32 && c <= 126) {
                sb.append(c);
            } else if (c == '\t') {
                sb.append("    ");
            } else if (c >= 160 && c <= 255) {
                sb.append(c);
            } else if (!Character.isISOControl(c)) {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    private static class PageWriter {
        private final PDDocument document;
        private final PDType1Font fontBold;
        private final PDType1Font fontRegular;
        private PDPageContentStream cs;
        private float y;

        PageWriter(PDDocument document, PDType1Font fontBold, PDType1Font fontRegular) throws IOException {
            this.document = document;
            this.fontBold = fontBold;
            this.fontRegular = fontRegular;
            newPage();
        }

        private void newPage() throws IOException {
            if (cs != null) {
                cs.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            cs = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < MARGIN) {
                newPage();
            }
        }

        void drawBanner(String title) throws IOException {
            ensureSpace(50);
            cs.setNonStrokingColor(new Color(30, 64, 175));
            cs.addRect(MARGIN, y - 36, CONTENT_WIDTH, 38);
            cs.fill();

            cs.beginText();
            cs.setNonStrokingColor(Color.WHITE);
            cs.setFont(fontBold, 16);
            cs.newLineAtOffset(MARGIN + 14, y - 23);
            cs.showText(title);
            cs.endText();

            cs.setNonStrokingColor(Color.BLACK);
            y -= 54;
        }

        void drawSectionHeader(String title) throws IOException {
            ensureSpace(28);
            cs.beginText();
            cs.setNonStrokingColor(new Color(30, 64, 175));
            cs.setFont(fontBold, 12.5f);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText(title);
            cs.endText();

            y -= 5;
            cs.setStrokingColor(new Color(203, 213, 225));
            cs.moveTo(MARGIN, y);
            cs.lineTo(PAGE_WIDTH - MARGIN, y);
            cs.stroke();

            cs.setNonStrokingColor(Color.BLACK);
            y -= 16;
        }

        void drawKeyValue(String key, String value) throws IOException {
            ensureSpace(16);
            cs.beginText();
            cs.setFont(fontBold, 10);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText(key + ": ");
            cs.setFont(fontRegular, 10);
            cs.showText(value != null ? value : "");
            cs.endText();
            y -= 15;
        }

        void drawWrappedText(String text, float fontSize, boolean bold) throws IOException {
            PDType1Font font = bold ? fontBold : fontRegular;
            List<String> lines = wrapLines(text, font, fontSize, CONTENT_WIDTH);
            for (String line : lines) {
                ensureSpace(fontSize + 5);
                cs.beginText();
                cs.setFont(font, fontSize);
                cs.newLineAtOffset(MARGIN, y);
                cs.showText(line);
                cs.endText();
                y -= (fontSize + 4.5f);
            }
        }

        void spacer(float height) {
            y -= height;
        }

        void close() throws IOException {
            if (cs != null) {
                cs.close();
                cs = null;
            }
        }

        private List<String> wrapLines(String text, PDType1Font font, float fontSize, float maxWidth) throws IOException {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isEmpty()) {
                return lines;
            }
            String[] words = text.split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                float width = font.getStringWidth(candidate) / 1000f * fontSize;
                if (width > maxWidth && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else if (width > maxWidth) {
                    // Break ultra-long unbroken word
                    lines.add(word);
                    current = new StringBuilder();
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines;
        }
    }
}
