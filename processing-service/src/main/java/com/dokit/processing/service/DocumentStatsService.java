package com.dokit.processing.service;

import com.dokit.processing.dto.DocumentStats;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DocumentStatsService {

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "that", "this", "with", "from", "your", "have", "are",
            "was", "were", "will", "can", "all", "not", "but", "into", "more", "about",
            "also", "they", "their", "them", "been", "has", "had", "which", "when", "what",
            "there", "these", "those", "such", "only", "other", "than", "then", "very",
            "some", "could", "would", "should", "each", "used", "using", "use", "our"
    );

    public DocumentStats calculateStats(String text, int pageCount) {
        if (text == null || text.isBlank()) {
            return DocumentStats.builder()
                    .pageCount(Math.max(1, pageCount))
                    .wordCount(0)
                    .characterCount(0)
                    .characterCountNoSpaces(0)
                    .lineCount(0)
                    .paragraphCount(0)
                    .sentenceCount(0)
                    .readingTimeMinutes(0)
                    .topKeywords("")
                    .summary("No readable text content found in document.")
                    .build();
        }

        String trimmed = text.trim();
        String[] words = trimmed.split("\\s+");
        int wordCount = words.length;
        int charCount = trimmed.length();
        int charNoSpaces = trimmed.replaceAll("\\s+", "").length();
        int lineCount = trimmed.split("\\R").length;
        int paragraphCount = (int) Arrays.stream(trimmed.split("(\\R\\s*\\R)+"))
                .filter(p -> !p.isBlank())
                .count();
        paragraphCount = Math.max(1, paragraphCount);

        String[] sentences = trimmed.split("(?<=[.!?])\\s+");
        int sentenceCount = Math.max(1, (int) Arrays.stream(sentences).filter(s -> !s.isBlank()).count());
        int readingTimeMinutes = Math.max(1, (int) Math.ceil(wordCount / 200.0));

        Map<String, Integer> termFreq = computeTermFrequencies(words);
        String topKeywords = termFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(8)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));

        String summary = buildExtractiveSummary(sentences, termFreq);

        return DocumentStats.builder()
                .pageCount(Math.max(1, pageCount))
                .wordCount(wordCount)
                .characterCount(charCount)
                .characterCountNoSpaces(charNoSpaces)
                .lineCount(lineCount)
                .paragraphCount(paragraphCount)
                .sentenceCount(sentenceCount)
                .readingTimeMinutes(readingTimeMinutes)
                .topKeywords(topKeywords)
                .summary(summary)
                .build();
    }

    private Map<String, Integer> computeTermFrequencies(String[] words) {
        Map<String, Integer> freq = new HashMap<>();
        for (String raw : words) {
            String clean = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (clean.length() >= 3 && !STOP_WORDS.contains(clean)) {
                freq.merge(clean, 1, Integer::sum);
            }
        }
        return freq;
    }

    private String buildExtractiveSummary(String[] sentences, Map<String, Integer> termFreq) {
        if (sentences.length <= 2) {
            String joined = String.join(" ", sentences).trim();
            return joined.length() > 600 ? joined.substring(0, 597) + "..." : joined;
        }

        record ScoredSentence(int index, String text, double score) {}
        List<ScoredSentence> scored = new ArrayList<>();
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (sentence.length() < 15) {
                continue;
            }
            String[] tokens = sentence.split("\\s+");
            double score = 0;
            for (String token : tokens) {
                String clean = token.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                score += termFreq.getOrDefault(clean, 0);
            }
            score = score / Math.max(1, tokens.length);
            if (i == 0) {
                score *= 1.25; // slight lead-sentence boost
            }
            scored.add(new ScoredSentence(i, sentence, score));
        }

        String summary = scored.stream()
                .sorted(Comparator.comparingDouble(ScoredSentence::score).reversed())
                .limit(3)
                .sorted(Comparator.comparingInt(ScoredSentence::index))
                .map(ScoredSentence::text)
                .collect(Collectors.joining(" "));

        if (summary.isBlank()) {
            summary = sentences[0].trim();
        }
        return summary.length() > 600 ? summary.substring(0, 597) + "..." : summary;
    }
}
