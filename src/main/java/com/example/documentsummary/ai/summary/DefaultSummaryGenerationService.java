package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.AiClientRouter;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.ai.prompt.AiPromptFactory;
import com.example.documentsummary.ai.prompt.AiPromptRequest;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.processing.deadline.ProcessingDeadline;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class DefaultSummaryGenerationService implements SummaryGenerationService {

    private final AiClientRouter aiClientRouter;
    private final AiPromptFactory aiPromptFactory;

    public DefaultSummaryGenerationService(
            AiClientRouter aiClientRouter,
            AiPromptFactory aiPromptFactory
    ) {
        this.aiClientRouter = Objects.requireNonNull(aiClientRouter, "aiClientRouter must not be null");
        this.aiPromptFactory = Objects.requireNonNull(aiPromptFactory, "aiPromptFactory must not be null");
    }

    @Override
    public GeneratedSummary generateSummary(
            AiProcessingPlan processingPlan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    ) {
        AiProcessingPlan nonNullPlan = Objects.requireNonNull(processingPlan, "processingPlan must not be null");
        List<DocumentChunk> nonNullChunks = List.copyOf(Objects.requireNonNull(chunks, "chunks must not be null"));
        ProcessingDeadline nonNullDeadline = Objects.requireNonNull(deadline, "deadline must not be null");

        if (nonNullChunks.isEmpty()) {
            throw new AiGenerationException("Cannot generate summary without chunks");
        }

        AiClient client = aiClientRouter.clientFor(nonNullPlan.profile().provider());

        if (nonNullChunks.size() == 1) {
            return generateSingleChunkSummary(client, nonNullPlan, nonNullChunks.getFirst(), nonNullDeadline);
        }

        return generateMultiChunkSummary(client, nonNullPlan, nonNullChunks, nonNullDeadline);
    }

    private GeneratedSummary generateSingleChunkSummary(
            AiClient client,
            AiProcessingPlan plan,
            DocumentChunk chunk,
            ProcessingDeadline deadline
    ) {
        deadline.checkNotExpired();

        AiPrompt prompt = aiPromptFactory.createPrompt(new AiPromptRequest(
                plan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                chunk.text(),
                null,
                null
        ));

        AiSummarizationResponse response = client.summarize(new AiSummarizationRequest(
                plan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                prompt,
                null,
                null
        ));

        deadline.checkNotExpired();

        return new GeneratedSummary(response.summaryText(), 1);
    }

    private GeneratedSummary generateMultiChunkSummary(
            AiClient client,
            AiProcessingPlan plan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    ) {
        List<String> chunkSummaries = new ArrayList<>();

        for (DocumentChunk chunk : chunks) {
            deadline.checkNotExpired();

            AiPrompt prompt = aiPromptFactory.createPrompt(new AiPromptRequest(
                    plan,
                    AiTaskType.CHUNK_SUMMARY,
                    chunk.text(),
                    chunk.index(),
                    chunks.size()
            ));

            AiSummarizationResponse response = client.summarize(new AiSummarizationRequest(
                    plan,
                    AiTaskType.CHUNK_SUMMARY,
                    prompt,
                    chunk.index(),
                    chunks.size()
            ));

            if (response.summaryText().isBlank()) {
                throw new AiGenerationException("AI returned blank chunk summary");
            }

            chunkSummaries.add(response.summaryText());

            deadline.checkNotExpired();
        }

        String combinedChunkSummaries = String.join("\n\n", chunkSummaries);

        deadline.checkNotExpired();

        AiPrompt prompt = aiPromptFactory.createPrompt(new AiPromptRequest(
                plan,
                AiTaskType.FINAL_COMBINED_SUMMARY,
                combinedChunkSummaries,
                null,
                null
        ));

        AiSummarizationResponse finalResponse = client.summarize(new AiSummarizationRequest(
                plan,
                AiTaskType.FINAL_COMBINED_SUMMARY,
                prompt,
                null,
                null
        ));

        deadline.checkNotExpired();

        return new GeneratedSummary(finalResponse.summaryText(), chunks.size() + 1);
    }
}
