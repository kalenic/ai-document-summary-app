package com.example.documentsummary.ai.summary;

import com.example.documentsummary.ai.client.AiClient;
import com.example.documentsummary.ai.client.AiClientRouter;
import com.example.documentsummary.ai.client.model.AiSummarizationRequest;
import com.example.documentsummary.ai.client.model.AiSummarizationResponse;
import com.example.documentsummary.ai.client.model.AiTaskType;
import com.example.documentsummary.ai.client.model.AiTokenUsage;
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

        AiClient client = requireClient(nonNullPlan.profile().provider());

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
        AiClient nonNullClient = Objects.requireNonNull(client, "client must not be null");
        AiProcessingPlan nonNullPlan = Objects.requireNonNull(plan, "plan must not be null");
        DocumentChunk nonNullChunk = Objects.requireNonNull(chunk, "chunk must not be null");
        ProcessingDeadline nonNullDeadline = Objects.requireNonNull(deadline, "deadline must not be null");

        nonNullDeadline.checkNotExpired();

        AiPrompt prompt = createRequiredPrompt(new AiPromptRequest(
                nonNullPlan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                nonNullChunk.text(),
                null,
                null
        ));

        AiSummarizationResponse response = summarizeRequired(nonNullClient, new AiSummarizationRequest(
                nonNullPlan,
                AiTaskType.SINGLE_DOCUMENT_SUMMARY,
                prompt,
                null,
                null
        ));

        nonNullDeadline.checkNotExpired();

        return new GeneratedSummary(
                requiredSummaryText(response),
                1,
                requiredTokenUsage(response)
        );
    }

    private GeneratedSummary generateMultiChunkSummary(
            AiClient client,
            AiProcessingPlan plan,
            List<DocumentChunk> chunks,
            ProcessingDeadline deadline
    ) {
        AiClient nonNullClient = Objects.requireNonNull(client, "client must not be null");
        AiProcessingPlan nonNullPlan = Objects.requireNonNull(plan, "plan must not be null");
        List<DocumentChunk> nonNullChunks = List.copyOf(Objects.requireNonNull(chunks, "chunks must not be null"));
        ProcessingDeadline nonNullDeadline = Objects.requireNonNull(deadline, "deadline must not be null");

        List<String> chunkSummaries = new ArrayList<>();
        AiTokenUsageAccumulator usageAccumulator = new AiTokenUsageAccumulator();

        for (DocumentChunk chunk : nonNullChunks) {
            DocumentChunk nonNullChunk = Objects.requireNonNull(chunk, "chunk must not be null");

            nonNullDeadline.checkNotExpired();

            AiPrompt prompt = createRequiredPrompt(new AiPromptRequest(
                    nonNullPlan,
                    AiTaskType.CHUNK_SUMMARY,
                    nonNullChunk.text(),
                    nonNullChunk.index(),
                    nonNullChunks.size()
            ));

            AiSummarizationResponse response = summarizeRequired(nonNullClient, new AiSummarizationRequest(
                    nonNullPlan,
                    AiTaskType.CHUNK_SUMMARY,
                    prompt,
                    nonNullChunk.index(),
                    nonNullChunks.size()
            ));

            String chunkSummaryText = requiredSummaryText(response);
            if (chunkSummaryText.isBlank()) {
                throw new AiGenerationException("AI returned blank chunk summary");
            }

            chunkSummaries.add(chunkSummaryText);
            usageAccumulator.add(requiredTokenUsage(response));

            nonNullDeadline.checkNotExpired();
        }

        String combinedChunkSummaries = String.join("\n\n", chunkSummaries);

        nonNullDeadline.checkNotExpired();

        AiPrompt prompt = createRequiredPrompt(new AiPromptRequest(
                nonNullPlan,
                AiTaskType.FINAL_COMBINED_SUMMARY,
                combinedChunkSummaries,
                null,
                null
        ));

        AiSummarizationResponse finalResponse = summarizeRequired(nonNullClient, new AiSummarizationRequest(
                nonNullPlan,
                AiTaskType.FINAL_COMBINED_SUMMARY,
                prompt,
                null,
                null
        ));

        nonNullDeadline.checkNotExpired();

        usageAccumulator.add(requiredTokenUsage(finalResponse));

        return new GeneratedSummary(
                requiredSummaryText(finalResponse),
                nonNullChunks.size() + 1,
                usageAccumulator.toUsage()
        );
    }

    private AiClient requireClient(AiProvider provider) {
        return Objects.requireNonNull(
                aiClientRouter.clientFor(provider),
                "aiClientRouter returned null client"
        );
    }

    private AiPrompt createRequiredPrompt(AiPromptRequest request) {
        return Objects.requireNonNull(
                aiPromptFactory.createPrompt(request),
                "aiPromptFactory returned null prompt"
        );
    }

    private AiSummarizationResponse summarizeRequired(
            AiClient client,
            AiSummarizationRequest request
    ) {
        AiClient nonNullClient = Objects.requireNonNull(client, "client must not be null");
        return Objects.requireNonNull(
                nonNullClient.summarize(request),
                "aiClient returned null response"
        );
    }

    private String requiredSummaryText(AiSummarizationResponse response) {
        AiSummarizationResponse nonNullResponse =
                Objects.requireNonNull(response, "response must not be null");

        return Objects.requireNonNull(
                nonNullResponse.summaryText(),
                "AI response summaryText must not be null"
        );
    }

    private AiTokenUsage requiredTokenUsage(AiSummarizationResponse response) {
        AiSummarizationResponse nonNullResponse =
                Objects.requireNonNull(response, "response must not be null");

        return Objects.requireNonNull(
                nonNullResponse.tokenUsage(),
                "AI response tokenUsage must not be null"
        );
    }
}
