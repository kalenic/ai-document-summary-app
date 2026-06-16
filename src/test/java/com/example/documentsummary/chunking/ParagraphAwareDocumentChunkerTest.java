package com.example.documentsummary.chunking;

import com.example.documentsummary.chunking.exception.DocumentTooLargeForChunkingException;
import com.example.documentsummary.chunking.model.ChunkingPlan;
import com.example.documentsummary.chunking.model.ChunkingResult;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.processing.token.ApproximateTokenEstimator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParagraphAwareDocumentChunkerTest {

    private final ParagraphAwareDocumentChunker chunker =
            new ParagraphAwareDocumentChunker(new ApproximateTokenEstimator());

    @Test
    void blankInputRejected() {
        assertThatThrownBy(() -> chunker.chunk("   ", plan(12_000, 0, 100, 120)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("normalizedText must not be blank");
    }

    @Test
    void smallTextProducesOneChunk() {
        ChunkingResult result = chunker.chunk("Hello world.", plan(12_000, 0, 100, 120));

        assertThat(result.chunks()).hasSize(1);
        assertThat(result.chunks().getFirst().index()).isZero();
        assertThat(result.chunks().getFirst().text()).isEqualTo("Hello world.");
        assertThat(result.estimatedAiCallCount()).isEqualTo(1);
    }

    @Test
    void paragraphOrderPreserved() {
        String text = "First paragraph.\n\nSecond paragraph.\n\nThird paragraph.";
        ChunkingResult result = chunker.chunk(text, plan(5, 0, 100, 120));

        assertThat(result.chunks()).hasSizeGreaterThan(1);
        assertThat(result.chunks().get(0).text()).contains("First paragraph.");
        assertThat(result.chunks().get(1).text()).contains("Second paragraph.");
        assertThat(result.chunks().get(2).text()).contains("Third paragraph.");
    }

    @Test
    void largeTextSplitIntoMultipleChunks() {
        String paragraph = "word ".repeat(200).trim();
        String text = paragraph + "\n\n" + paragraph + "\n\n" + paragraph;

        ChunkingResult result = chunker.chunk(text, plan(50, 0, 100, 120));

        assertThat(result.chunks().size()).isGreaterThan(1);
        assertThat(result.estimatedAiCallCount()).isEqualTo(result.chunks().size() + 1);
    }

    @Test
    void singleHugeParagraphSplitBySentence() {
        String sentence = "Alpha beta gamma delta. ";
        String paragraph = sentence.repeat(80).trim();

        ChunkingResult result = chunker.chunk(paragraph, plan(40, 0, 100, 120));

        assertThat(result.chunks().size()).isGreaterThan(1);
    }

    @Test
    void singleHugeSentenceSplitByCharacterWindows() {
        String sentence = "x".repeat(500);

        ChunkingResult result = chunker.chunk(sentence, plan(10, 0, 100, 120));

        assertThat(result.chunks().size()).isGreaterThan(1);
        assertThat(result.chunks()).allSatisfy(chunk -> assertThat(chunk.text()).isNotBlank());
    }

    @Test
    void maxChunksExceededThrows() {
        String paragraph = "word ".repeat(80).trim();
        String text = paragraph + "\n\n" + paragraph + "\n\n" + paragraph;

        assertThatThrownBy(() -> chunker.chunk(text, plan(10, 0, 2, 120)))
                .isInstanceOf(DocumentTooLargeForChunkingException.class)
                .hasMessageContaining("maximum chunk count");
    }

    @Test
    void maxAiCallsPerJobExceededThrows() {
        String paragraph = "word ".repeat(80).trim();
        String text = paragraph + "\n\n" + paragraph + "\n\n" + paragraph;

        assertThatThrownBy(() -> chunker.chunk(text, plan(10, 0, 100, 3)))
                .isInstanceOf(DocumentTooLargeForChunkingException.class)
                .hasMessageContaining("maximum AI call count");
    }

    @Test
    void chunkIndexesStartAtZeroAndIncrement() {
        String text = "alpha\n\nbeta\n\ngamma\n\ndelta";

        ChunkingResult result = chunker.chunk(text, plan(5, 0, 100, 120));

        for (int i = 0; i < result.chunks().size(); i++) {
            DocumentChunk chunk = result.chunks().get(i);
            assertThat(chunk.index()).isEqualTo(i);
        }
    }

    @Test
    void estimatedAiCallCountForSingleChunkIsOne() {
        ChunkingResult result = chunker.chunk("short text", plan(12_000, 0, 100, 120));

        assertThat(result.estimatedAiCallCount()).isEqualTo(1);
    }

    @Test
    void estimatedAiCallCountForMultipleChunksIsChunksPlusOne() {
        String text = "para\n\n".repeat(10);

        ChunkingResult result = chunker.chunk(text.trim(), plan(5, 0, 100, 120));

        assertThat(result.chunks().size()).isGreaterThan(1);
        assertThat(result.estimatedAiCallCount()).isEqualTo(result.chunks().size() + 1);
    }

    private ChunkingPlan plan(int maxTokensPerChunk, int overlapTokens, int maxChunks, int maxAiCallsPerJob) {
        return new ChunkingPlan(maxTokensPerChunk, overlapTokens, maxChunks, maxAiCallsPerJob);
    }
}
