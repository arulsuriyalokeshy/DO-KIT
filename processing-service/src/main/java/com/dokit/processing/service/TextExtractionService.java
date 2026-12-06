package com.dokit.processing.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Service
@Slf4j
public class TextExtractionService {

    public record ExtractionResult(String text, int pageCount) {}

    public ExtractionResult extract(InputStream inputStream, String contentType, String fileName) {
        try {
            byte[] bytes = inputStream.readAllBytes();
            if (bytes.length == 0) {
                return new ExtractionResult("", 1);
            }

            if (isPdf(contentType, fileName)) {
                return extractPdf(bytes, fileName);
            }

            if (isPlainText(contentType, fileName)) {
                String text = new String(bytes, StandardCharsets.UTF_8).trim();
                int pages = estimatePages(text);
                log.info("Extracted {} characters across {} page(s) from TXT '{}'",
                        text.length(), pages, fileName);
                return new ExtractionResult(text, pages);
            }

            // Use Apache Tika for DOCX and other rich formats
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            if (fileName != null) {
                metadata.set("resourceName", fileName);
            }
            AutoDetectParser parser = new AutoDetectParser();
            ParseContext context = new ParseContext();
            try (ByteArrayInputStream tikaStream = new ByteArrayInputStream(bytes)) {
                parser.parse(tikaStream, handler, metadata, context);
            }
            String extractedText = handler.toString();
            extractedText = extractedText != null ? extractedText.trim() : "";
            int pages = estimatePages(extractedText);

            log.info("Extracted {} characters across {} page(s) from '{}'",
                    extractedText.length(), pages, fileName);
            return new ExtractionResult(extractedText, pages);
        } catch (Exception e) {
            throw new RuntimeException("Failed to extract text from document '" + fileName + "': " + e.getMessage(), e);
        }
    }

    private ExtractionResult extractPdf(byte[] bytes, String fileName) throws Exception {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(pdf);
            text = text != null ? text.trim() : "";
            int pageCount = Math.max(1, pdf.getNumberOfPages());
            log.info("Extracted {} characters across {} PDF page(s) from '{}'",
                    text.length(), pageCount, fileName);
            return new ExtractionResult(text, pageCount);
        }
    }

    private boolean isPdf(String contentType, String fileName) {
        return "application/pdf".equalsIgnoreCase(contentType)
                || (fileName != null && fileName.toLowerCase().endsWith(".pdf"));
    }

    private boolean isPlainText(String contentType, String fileName) {
        return "text/plain".equalsIgnoreCase(contentType)
                || (fileName != null && fileName.toLowerCase().endsWith(".txt"));
    }

    private int estimatePages(String text) {
        if (text == null || text.isBlank()) {
            return 1;
        }
        int wordCount = text.trim().split("\\s+").length;
        return Math.max(1, (int) Math.ceil(wordCount / 300.0));
    }
}
