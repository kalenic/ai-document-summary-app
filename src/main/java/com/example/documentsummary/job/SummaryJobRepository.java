package com.example.documentsummary.job;

import com.example.documentsummary.job.view.StorageCleanupJobView;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SummaryJobRepository extends JpaRepository<SummaryJob, UUID> {

    @Modifying
    @Query(value = """
        UPDATE summary_jobs
        SET status = 'PROCESSING',
            attempt_count = attempt_count + 1,
            processing_owner = :workerId,
            processing_lock_expires_at = :lockExpiresAt,
            started_at = COALESCE(started_at, :now),
            updated_at = :now,
            version = version + 1
        WHERE id = :jobId
          AND status = 'PENDING'
          AND attempt_count < max_attempts
        """, nativeQuery = true)
    int tryClaimForProcessing(
            @Param("jobId") UUID jobId,
            @Param("workerId") String workerId,
            @Param("lockExpiresAt") Instant lockExpiresAt,
            @Param("now") Instant now
    );

    @Modifying
    @Query(value = """
        UPDATE summary_jobs
        SET status = 'COMPLETED',
            result_type = 'SUMMARY_CREATED',
            error_code = NULL,
            error_message = NULL,

            summary_text = :summaryText,

            extracted_character_count = :characterCount,
            extracted_word_count = :wordCount,

            estimated_input_tokens = :estimatedInputTokens,
            estimated_output_tokens = :estimatedOutputTokens,
            chunk_count = :chunkCount,
            ai_call_count = :aiCallCount,
            ai_input_tokens = :aiInputTokens,
            ai_output_tokens = :aiOutputTokens,
            ai_total_tokens = :aiTotalTokens,
            ai_token_usage_source = :aiTokenUsageSource,

            selected_mode = :selectedMode,
            selected_ai_provider = :selectedProvider,
            selected_ai_model = :selectedModel,

            completed_at = :now,
            failed_at = NULL,
            result_expires_at = :resultExpiresAt,

            processing_owner = NULL,
            processing_lock_expires_at = NULL,

            updated_at = :now,
            version = version + 1
        WHERE id = :jobId
          AND status = 'PROCESSING'
        """, nativeQuery = true)
    int markCompletedWithSummary(
            @Param("jobId") UUID jobId,
            @Param("summaryText") String summaryText,
            @Param("characterCount") Integer characterCount,
            @Param("wordCount") Integer wordCount,
            @Param("estimatedInputTokens") Integer estimatedInputTokens,
            @Param("estimatedOutputTokens") Integer estimatedOutputTokens,
            @Param("chunkCount") Integer chunkCount,
            @Param("aiCallCount") Integer aiCallCount,
            @Param("aiInputTokens") Integer aiInputTokens,
            @Param("aiOutputTokens") Integer aiOutputTokens,
            @Param("aiTotalTokens") Integer aiTotalTokens,
            @Param("aiTokenUsageSource") String aiTokenUsageSource,
            @Param("selectedMode") String selectedMode,
            @Param("selectedProvider") String selectedProvider,
            @Param("selectedModel") String selectedModel,
            @Param("now") Instant now,
            @Param("resultExpiresAt") Instant resultExpiresAt
    );

    @Modifying
    @Query(value = """
        UPDATE summary_jobs
        SET status = 'COMPLETED',
            result_type = :resultType,
            error_code = NULL,
            error_message = NULL,

            summary_text = NULL,

            extracted_character_count = :characterCount,
            extracted_word_count = :wordCount,
            estimated_input_tokens = :estimatedInputTokens,

            estimated_output_tokens = NULL,
            chunk_count = NULL,
            ai_call_count = NULL,
            ai_input_tokens = NULL,
            ai_output_tokens = NULL,
            ai_total_tokens = NULL,
            ai_token_usage_source = NULL,

            selected_mode = NULL,
            selected_ai_provider = NULL,
            selected_ai_model = NULL,

            completed_at = :now,
            failed_at = NULL,
            result_expires_at = :resultExpiresAt,

            processing_owner = NULL,
            processing_lock_expires_at = NULL,

            updated_at = :now,
            version = version + 1
        WHERE id = :jobId
          AND status = 'PROCESSING'
        """, nativeQuery = true)
    int markCompletedWithoutSummary(
            @Param("jobId") UUID jobId,
            @Param("resultType") String resultType,
            @Param("characterCount") Integer characterCount,
            @Param("wordCount") Integer wordCount,
            @Param("estimatedInputTokens") Integer estimatedInputTokens,
            @Param("now") Instant now,
            @Param("resultExpiresAt") Instant resultExpiresAt
    );

    @Modifying
    @Query(value = """
        UPDATE summary_jobs
        SET status = 'FAILED',
            result_type = NULL,

            error_code = :errorCode,
            error_message = :errorMessage,

            summary_text = NULL,

            extracted_character_count = :characterCount,
            extracted_word_count = :wordCount,
            estimated_input_tokens = :estimatedInputTokens,
            estimated_output_tokens = NULL,
            chunk_count = :chunkCount,
            ai_call_count = :aiCallCount,
            ai_input_tokens = NULL,
            ai_output_tokens = NULL,
            ai_total_tokens = NULL,
            ai_token_usage_source = NULL,

            selected_mode = :selectedMode,
            selected_ai_provider = :selectedProvider,
            selected_ai_model = :selectedModel,

            completed_at = NULL,
            failed_at = :now,
            result_expires_at = :resultExpiresAt,

            processing_owner = NULL,
            processing_lock_expires_at = NULL,

            updated_at = :now,
            version = version + 1
        WHERE id = :jobId
          AND status = 'PROCESSING'
        """, nativeQuery = true)
    int markFailed(
            @Param("jobId") UUID jobId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("characterCount") Integer characterCount,
            @Param("wordCount") Integer wordCount,
            @Param("estimatedInputTokens") Integer estimatedInputTokens,
            @Param("chunkCount") Integer chunkCount,
            @Param("aiCallCount") Integer aiCallCount,
            @Param("selectedMode") String selectedMode,
            @Param("selectedProvider") String selectedProvider,
            @Param("selectedModel") String selectedModel,
            @Param("now") Instant now,
            @Param("resultExpiresAt") Instant resultExpiresAt
    );

    @Modifying
    @Query(value = """
        UPDATE summary_jobs
        SET status = 'PENDING',
            result_type = NULL,
            error_code = NULL,
            error_message = NULL,

            summary_text = NULL,

            ai_input_tokens = NULL,
            ai_output_tokens = NULL,
            ai_total_tokens = NULL,
            ai_token_usage_source = NULL,

            selected_mode = NULL,
            selected_ai_provider = NULL,
            selected_ai_model = NULL,

            completed_at = NULL,
            failed_at = NULL,
            result_expires_at = NULL,

            processing_owner = NULL,
            processing_lock_expires_at = NULL,

            updated_at = :now,
            version = version + 1
        WHERE id = :jobId
          AND status = 'PROCESSING'
        """, nativeQuery = true)
    int resetToPendingForRetry(
            @Param("jobId") UUID jobId,
            @Param("now") Instant now
    );

    @Query(value = """
        SELECT * FROM summary_jobs
        WHERE status = 'PROCESSING'
          AND processing_lock_expires_at < :now
        ORDER BY processing_lock_expires_at
        LIMIT :batchSize
        """, nativeQuery = true)
    List<com.example.documentsummary.job.SummaryJob> findStaleProcessingJobs(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM summary_jobs
        WHERE id IN (
            SELECT id
            FROM summary_jobs
            WHERE status IN ('COMPLETED', 'FAILED')
              AND result_expires_at < :now
              AND (
                  storage_deleted_at IS NOT NULL
                  OR storage_bucket IS NULL
                  OR storage_key IS NULL
              )
            ORDER BY result_expires_at
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int deleteExpiredTerminalJobs(@Param("now") Instant now, @Param("batchSize") int batchSize);

    @Query("""
            select new com.example.documentsummary.job.view.StorageCleanupJobView(
                j.id,
                j.storageBucket,
                j.storageKey
            )
            from SummaryJob j
            where j.storageDeletedAt is null
              and j.storageBucket is not null
              and j.storageKey is not null
              and j.status in (
                  com.example.documentsummary.job.model.SummaryJobStatus.COMPLETED,
                  com.example.documentsummary.job.model.SummaryJobStatus.FAILED
              )
            order by j.updatedAt asc
            """)
    List<StorageCleanupJobView> findTerminalJobsWithUndeletedStorage(Pageable pageable);

    @Modifying
    @Transactional
    @Query("""
            update SummaryJob j
            set j.storageDeletedAt = :deletedAt,
                j.updatedAt = :updatedAt,
                j.version = j.version + 1
            where j.id = :jobId
              and j.storageDeletedAt is null
            """)
    int markStorageDeleted(
            @Param("jobId") UUID jobId,
            @Param("deletedAt") Instant deletedAt,
            @Param("updatedAt") Instant updatedAt
    );
}

