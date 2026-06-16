package com.example.documentsummary.chunking;

import com.example.documentsummary.chunking.exception.DocumentTooLargeForChunkingException;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.ChunkingResult;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.processing.token.TokenEstimator;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ParagraphAwareDocumentChunker implements DocumentChunker {

    private static final Pattern PARAGRAPH_SEPARATOR = Pattern.compile("\\n\\s*\\n");
    private static final Pattern SENTENCE_SEPARATOR = Pattern.compile("(?<=[.!?])\\s+");

    private final TokenEstimator tokenEstimator;

    public ParagraphAwareDocumentChunker(TokenEstimator tokenEstimator) {
        this.tokenEstimator = tokenEstimator;
    }

    @Override
    public ChunkingResult chunk(String normalizedText, ChunkingPlan plan) {
        if (normalizedText == null || normalizedText.isBlank()) {
            throw new IllegalArgumentException("normalizedText must not be blank");
        }

        List<String> chunkTexts = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String paragraph : splitParagraphs(normalizedText)) {
            addPiece(chunkTexts, current, paragraph, plan);
        }

        if (!current.isEmpty()) {
            chunkTexts.add(current.toString().trim());
        }

        if (plan.overlapTokens() > 0 && chunkTexts.size() > 1) {
            chunkTexts = applyOverlap(chunkTexts, plan);
        }

        if (chunkTexts.size() > plan.maxChunks()) {
            throw new DocumentTooLargeForChunkingException("Document exceeds maximum chunk count");
        }

        int estimatedAiCallCount = chunkTexts.size() == 1 ? 1 : chunkTexts.size() + 1;
        if (estimatedAiCallCount > plan.maxAiCallsPerJob()) {
            throw new DocumentTooLargeForChunkingException("Document exceeds maximum AI call count");
        }

        List<DocumentChunk> chunks = new ArrayList<>();
        for (int i = 0; i < chunkTexts.size(); i++) {
            String text = chunkTexts.get(i);
            int estimatedTokens = tokenEstimator.estimate(text).estimatedInputTokens();
            chunks.add(new DocumentChunk(i, text, estimatedTokens));
        }

        return new ChunkingResult(chunks, estimatedAiCallCount);
    }

    private void addPiece(List<String> chunkTexts, StringBuilder current, String piece, ChunkingPlan plan) {
        String trimmed = piece.trim();
        if (trimmed.isBlank()) {
            return;
        }

        int pieceTokens = tokenEstimator.estimate(trimmed).estimatedInputTokens();
        if (pieceTokens > plan.maxTokensPerChunk()) {
            if (piece.equals(trimmed) && containsSentenceBoundary(trimmed)) {
                for (String sentence : splitSentences(trimmed)) {
                    addPiece(chunkTexts, current, sentence, plan);
                }
                return;
            }
            for (String window : splitCharacterWindows(trimmed, plan.maxTokensPerChunk())) {
                addPiece(chunkTexts, current, window, plan);
            }
            return;
        }

        String candidate = current.isEmpty() ? trimmed : current + "\n\n" + trimmed;
        int candidateTokens = tokenEstimator.estimate(candidate).estimatedInputTokens();
        if (!current.isEmpty() && candidateTokens > plan.maxTokensPerChunk()) {
            chunkTexts.add(current.toString().trim());
            current.setLength(0);
            addPiece(chunkTexts, current, trimmed, plan);
            return;
        }

        current.setLength(0);
        current.append(candidate);
    }

    private List<String> splitParagraphs(String normalizedText) {
        return Arrays.stream(PARAGRAPH_SEPARATOR.split(normalizedText))
                .map(String::trim)
                .filter(text -> !text.isBlank())
                .toList();
    }

    private List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        for (String sentence : SENTENCE_SEPARATOR.split(text.trim())) {
            String trimmed = sentence.trim();
            if (!trimmed.isBlank()) {
                sentences.add(trimmed);
            }
        }
        if (sentences.isEmpty()) {
            sentences.add(text.trim());
        }
        return sentences;
    }

    private List<String> splitCharacterWindows(String text, int maxTokensPerChunk) {
        int maxCharactersPerWindow = maxTokensPerChunk * 4;
        List<String> windows = new ArrayList<>();
        for (int start = 0; start < text.length(); start += maxCharactersPerWindow) {
            int end = Math.min(start + maxCharactersPerWindow, text.length());
            String window = text.substring(start, end).trim();
            if (!window.isBlank()) {
                windows.add(window);
            }
        }
        if (windows.isEmpty()) {
            windows.add(text.trim());
        }
        return windows;
    }

    private boolean containsSentenceBoundary(String text) {
        return SENTENCE_SEPARATOR.matcher(text).find();
    }

    private List<String> applyOverlap(List<String> chunkTexts, ChunkingPlan plan) {
        List<String> overlapped = new ArrayList<>();
        overlapped.add(chunkTexts.getFirst());

        int overlapCharacters = plan.overlapTokens() * 4;
        for (int i = 1; i < chunkTexts.size(); i++) {
            String previous = chunkTexts.get(i - 1);
            String current = chunkTexts.get(i);
            String suffix = previous.length() <= overlapCharacters
                    ? previous
                    : previous.substring(previous.length() - overlapCharacters);

            String combined = suffix.isBlank() ? current : suffix + "\n\n" + current;
            int combinedTokens = tokenEstimator.estimate(combined).estimatedInputTokens();
            if (combinedTokens <= plan.maxTokensPerChunk()) {
                overlapped.add(combined.trim());
            } else {
                overlapped.add(current);
            }
        }

        return overlapped;
    }
}
