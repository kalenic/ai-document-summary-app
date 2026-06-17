package com.example.documentsummary.job;

import com.example.documentsummary.ai.client.model.AiTokenUsageSource;
import com.example.documentsummary.ai.model.AiProvider;
import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.job.model.AiSelectionType;
import com.example.documentsummary.job.model.SummaryJobErrorCode;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.job.model.SummaryResultType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "summary_jobs")
public class SummaryJob {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SummaryJobStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_type")
    private SummaryResultType resultType;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_code")
    private SummaryJobErrorCode errorCode;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "storage_bucket", nullable = false, length = 255)
    private String storageBucket;

    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "storage_expires_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant storageExpiresAt;

    @Column(name = "storage_deleted_at", columnDefinition = "TIMESTAMPTZ")
    private Instant storageDeletedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "selection_type", nullable = false, length = 30)
    private AiSelectionType selectionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "requested_mode", length = 50)
    private AiSummaryMode requestedMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "selected_mode", length = 50)
    private AiSummaryMode selectedMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "selected_ai_provider", length = 80)
    private AiProvider selectedAiProvider;

    @Column(name = "selected_ai_model", length = 120)
    private String selectedAiModel;

    @Column(name = "summary_text")
    private String summaryText;

    @Column(name = "extracted_character_count")
    private Integer extractedCharacterCount;

    @Column(name = "extracted_word_count")
    private Integer extractedWordCount;

    @Column(name = "estimated_input_tokens")
    private Integer estimatedInputTokens;

    @Column(name = "estimated_output_tokens")
    private Integer estimatedOutputTokens;

    @Column(name = "chunk_count")
    private Integer chunkCount;

    @Column(name = "ai_call_count")
    private Integer aiCallCount;

    @Column(name = "ai_input_tokens")
    private Integer aiInputTokens;

    @Column(name = "ai_output_tokens")
    private Integer aiOutputTokens;

    @Column(name = "ai_total_tokens")
    private Integer aiTotalTokens;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_token_usage_source", length = 30)
    private AiTokenUsageSource aiTokenUsageSource;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "processing_owner", length = 255)
    private String processingOwner;

    @Column(name = "processing_lock_expires_at", columnDefinition = "TIMESTAMPTZ")
    private Instant processingLockExpiresAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "started_at", columnDefinition = "TIMESTAMPTZ")
    private Instant startedAt;

    @Column(name = "completed_at", columnDefinition = "TIMESTAMPTZ")
    private Instant completedAt;

    @Column(name = "failed_at", columnDefinition = "TIMESTAMPTZ")
    private Instant failedAt;

    @Column(name = "result_expires_at", columnDefinition = "TIMESTAMPTZ")
    private Instant resultExpiresAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    // JPA
    protected SummaryJob() {
    }

    // ---- getters used by repositories/views ----
    public UUID getId() {
        return id;
    }

    public SummaryJobStatus getStatus() {
        return status;
    }

    public SummaryResultType getResultType() {
        return resultType;
    }

    public SummaryJobErrorCode getErrorCode() {
        return errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public String getStorageBucket() {
        return storageBucket;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Instant getStorageExpiresAt() {
        return storageExpiresAt;
    }

    public Instant getStorageDeletedAt() {
        return storageDeletedAt;
    }

    public AiSelectionType getSelectionType() {
        return selectionType;
    }

    public AiSummaryMode getRequestedMode() {
        return requestedMode;
    }

    public AiSummaryMode getSelectedMode() {
        return selectedMode;
    }

    public AiProvider getSelectedAiProvider() {
        return selectedAiProvider;
    }

    public String getSelectedAiModel() {
        return selectedAiModel;
    }

    public String getSummaryText() {
        return summaryText;
    }

    public Integer getExtractedCharacterCount() {
        return extractedCharacterCount;
    }

    public Integer getExtractedWordCount() {
        return extractedWordCount;
    }

    public Integer getEstimatedInputTokens() {
        return estimatedInputTokens;
    }

    public Integer getEstimatedOutputTokens() {
        return estimatedOutputTokens;
    }

    public Integer getChunkCount() {
        return chunkCount;
    }

    public Integer getAiCallCount() {
        return aiCallCount;
    }

    public Integer getAiInputTokens() {
        return aiInputTokens;
    }

    public Integer getAiOutputTokens() {
        return aiOutputTokens;
    }

    public Integer getAiTotalTokens() {
        return aiTotalTokens;
    }

    public AiTokenUsageSource getAiTokenUsageSource() {
        return aiTokenUsageSource;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public String getProcessingOwner() {
        return processingOwner;
    }

    public Instant getProcessingLockExpiresAt() {
        return processingLockExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getFailedAt() {
        return failedAt;
    }

    public Instant getResultExpiresAt() {
        return resultExpiresAt;
    }

    public long getVersion() {
        return version;
    }

    // JPA setters (kept package-private)
    void setId(UUID id) {
        this.id = id;
    }

    void setStatus(SummaryJobStatus status) {
        this.status = status;
    }

    void setResultType(SummaryResultType resultType) {
        this.resultType = resultType;
    }

    void setErrorCode(SummaryJobErrorCode errorCode) {
        this.errorCode = errorCode;
    }

    void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    void setContentType(String contentType) {
        this.contentType = contentType;
    }

    void setFileSizeBytes(long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    void setStorageBucket(String storageBucket) {
        this.storageBucket = storageBucket;
    }

    void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    void setStorageExpiresAt(Instant storageExpiresAt) {
        this.storageExpiresAt = storageExpiresAt;
    }

    void setStorageDeletedAt(Instant storageDeletedAt) {
        this.storageDeletedAt = storageDeletedAt;
    }

    void setSelectionType(AiSelectionType selectionType) {
        this.selectionType = selectionType;
    }

    void setRequestedMode(AiSummaryMode requestedMode) {
        this.requestedMode = requestedMode;
    }

    void setSelectedMode(AiSummaryMode selectedMode) {
        this.selectedMode = selectedMode;
    }

    void setSelectedAiProvider(AiProvider selectedAiProvider) {
        this.selectedAiProvider = selectedAiProvider;
    }

    void setSelectedAiModel(String selectedAiModel) {
        this.selectedAiModel = selectedAiModel;
    }

    void setSummaryText(String summaryText) {
        this.summaryText = summaryText;
    }

    void setExtractedCharacterCount(Integer extractedCharacterCount) {
        this.extractedCharacterCount = extractedCharacterCount;
    }

    void setExtractedWordCount(Integer extractedWordCount) {
        this.extractedWordCount = extractedWordCount;
    }

    void setEstimatedInputTokens(Integer estimatedInputTokens) {
        this.estimatedInputTokens = estimatedInputTokens;
    }

    void setEstimatedOutputTokens(Integer estimatedOutputTokens) {
        this.estimatedOutputTokens = estimatedOutputTokens;
    }

    void setChunkCount(Integer chunkCount) {
        this.chunkCount = chunkCount;
    }

    void setAiCallCount(Integer aiCallCount) {
        this.aiCallCount = aiCallCount;
    }

    void setAiInputTokens(Integer aiInputTokens) {
        this.aiInputTokens = aiInputTokens;
    }

    void setAiOutputTokens(Integer aiOutputTokens) {
        this.aiOutputTokens = aiOutputTokens;
    }

    void setAiTotalTokens(Integer aiTotalTokens) {
        this.aiTotalTokens = aiTotalTokens;
    }

    void setAiTokenUsageSource(AiTokenUsageSource aiTokenUsageSource) {
        this.aiTokenUsageSource = aiTokenUsageSource;
    }

    void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    void setProcessingOwner(String processingOwner) {
        this.processingOwner = processingOwner;
    }

    void setProcessingLockExpiresAt(Instant processingLockExpiresAt) {
        this.processingLockExpiresAt = processingLockExpiresAt;
    }

    void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    void setFailedAt(Instant failedAt) {
        this.failedAt = failedAt;
    }

    void setResultExpiresAt(Instant resultExpiresAt) {
        this.resultExpiresAt = resultExpiresAt;
    }

    void setVersion(long version) {
        this.version = version;
    }
}

