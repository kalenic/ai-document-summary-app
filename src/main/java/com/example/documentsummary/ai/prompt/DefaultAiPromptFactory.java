package com.example.documentsummary.ai.prompt;

import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class DefaultAiPromptFactory implements AiPromptFactory {

    @Override
    public AiPrompt createPrompt(AiPromptRequest request) {
        AiPromptRequest nonNullRequest = Objects.requireNonNull(request, "request must not be null");

        return switch (nonNullRequest.taskType()) {
            case SINGLE_DOCUMENT_SUMMARY -> singleDocumentPrompt(nonNullRequest);
            case CHUNK_SUMMARY -> chunkSummaryPrompt(nonNullRequest);
            case FINAL_COMBINED_SUMMARY -> finalCombinedSummaryPrompt(nonNullRequest);
        };
    }

    private AiPrompt singleDocumentPrompt(AiPromptRequest request) {
        return new AiPrompt(
                baseSystemInstruction(request),
                """
                Summarize the following document.

                Requirements:
                - Produce a clear, useful summary.
                - Preserve the most important facts, decisions, constraints, risks, and conclusions.
                - Do not invent information.
                - If the document is technical, keep technical details that affect implementation or decisions.
                - Keep the summary concise but complete enough to be useful.

                Document:
                """,
                request.sourceText()
        );
    }

    private AiPrompt chunkSummaryPrompt(AiPromptRequest request) {
        return new AiPrompt(
                baseSystemInstruction(request),
                """
                Summarize this document chunk.

                This is chunk %d of %d.

                Requirements:
                - Preserve important facts, decisions, constraints, risks, entities, numbers, dates, and conclusions.
                - Do not invent information.
                - Keep details that may be needed when combining chunk summaries later.
                - Do not refer to information outside this chunk.

                Chunk:
                """.formatted(request.chunkIndex() + 1, request.totalChunks()),
                request.sourceText()
        );
    }

    private AiPrompt finalCombinedSummaryPrompt(AiPromptRequest request) {
        return new AiPrompt(
                baseSystemInstruction(request),
                """
                Combine the following chunk summaries into one coherent final summary.

                Requirements:
                - Remove duplication.
                - Preserve important facts, decisions, constraints, risks, entities, numbers, dates, and conclusions.
                - Do not invent information.
                - Organize the result clearly.
                - If there are contradictions between chunk summaries, mention them cautiously.

                Chunk summaries:
                """,
                request.sourceText()
        );
    }

    private String baseSystemInstruction(AiPromptRequest request) {
        return """
                You are a careful document summarization assistant.

                Selected mode: %s.
                Provider profile: %s.
                Model: %s.

                General rules:
                - Use only the supplied source text.
                - Do not fabricate facts.
                - Do not expose hidden reasoning.
                - Do not mention implementation details of the summarization pipeline.
                - Write in a clear professional style.
                """.formatted(
                request.processingPlan().selectedMode(),
                request.processingPlan().profile().profileId(),
                request.processingPlan().profile().model()
        );
    }
}
