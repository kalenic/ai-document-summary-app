package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.AiClientRouter;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.exception.AiGenerationException;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.plan.AiProcessingPlan;
import com.example.documentsummary.ai.prompt.AiPrompt;
import com.example.documentsummary.ai.prompt.AiPromptFactory;
import com.example.documentsummary.ai.prompt.AiPromptRequest;
import com.example.documentsummary.ai.summary.model.GeneratedSummary;
import com.example.documentsummary.ai.summary.usage.AiTokenUsageAccumulator;
import com.example.documentsummary.chunking.model.DocumentChunk;
import com.example.documentsummary.processing.deadline.ProcessingDeadline;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class DefaultSummaryGenerationService implements SummaryGenerationService {

    private final AiClientRouter aiClientRouter;
    private final AiPromptFactory aiPromptFactory;

    public DefaultSummaryGenerationService(
            AiClientRouter aiClientRouter,
            AiPromptFactory aiPromptFactory
    ) {
        this.aiClientRouter = aiClientRouter;
        this.aiPromptFactory = aiPromptFactory;
    }

    @Override
    public GeneratedSummary generateSummary(
            AiProcessingPlan processingPlan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    ) {
        List<DocumentChunk> copiedChunks = List.copyOf(chunks);

        if (copiedChunks.isEmpty()) {
            throw new AiGenerationException("Cannot generate summary without chunks");
        }

        AiClient client = aiClientRouter.clientFor(processingPlan.profile().provider());

        if (copiedChunks.size() == 1) {
            return generateSingleChunkSummary(client, processingPlan, copiedChunks.getFirst(), deadline);
        }

        return generateMultiChunkSummary(client, processingPlan, copiedChunks, deadline);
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

        return new GeneratedSummary(
                requiredSummaryText(response),
                1,
                response.tokenUsage()
        );
    }

    private GeneratedSummary generateMultiChunkSummary(
            AiClient client,
            AiProcessingPlan plan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    ) {
        List<String> chunkSummaries = new ArrayList<>();
        AiTokenUsageAccumulator usageAccumulator = new AiTokenUsageAccumulator();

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

            String chunkSummaryText = requiredSummaryText(response);
            if (chunkSummaryText.isBlank()) {
                throw new AiGenerationException("AI returned blank chunk summary");
            }

            chunkSummaries.add(chunkSummaryText);
            usageAccumulator.add(response.tokenUsage());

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

        usageAccumulator.add(finalResponse.tokenUsage());

        return new GeneratedSummary(
                requiredSummaryText(finalResponse),
                chunks.size() + 1,
                usageAccumulator.toUsage()
        );
    }

    private String requiredSummaryText(AiSummarizationResponse response) {
        String summaryText = response.summaryText();
        if (summaryText == null) {
            throw new AiGenerationException("AI response summaryText must not be null");
        }
        return summaryText;
    }
}
