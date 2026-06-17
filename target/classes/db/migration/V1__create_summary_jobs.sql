CREATE TABLE summary_jobs (
    id UUID PRIMARY KEY,

    status VARCHAR(30) NOT NULL,

    result_type VARCHAR(50),

    error_code VARCHAR(80),
    error_message VARCHAR(1000),

    original_filename VARCHAR(255),
    content_type VARCHAR(150) NOT NULL,
    file_size_bytes BIGINT NOT NULL,

    storage_bucket VARCHAR(255) NOT NULL,
    storage_key TEXT NOT NULL,
    storage_expires_at TIMESTAMPTZ NOT NULL,
    storage_deleted_at TIMESTAMPTZ,

    selection_type VARCHAR(30) NOT NULL,
    requested_mode VARCHAR(50),
    selected_mode VARCHAR(50),

    selected_ai_provider VARCHAR(80),
    selected_ai_model VARCHAR(120),

    summary_text TEXT,

    extracted_character_count INTEGER,
    extracted_word_count INTEGER,
    estimated_input_tokens INTEGER,
    estimated_output_tokens INTEGER,
    chunk_count INTEGER,
    ai_call_count INTEGER,

    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 3,

    processing_owner VARCHAR(255),
    processing_lock_expires_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,
    result_expires_at TIMESTAMPTZ,

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_summary_jobs_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),

    CONSTRAINT chk_summary_jobs_result_type
        CHECK (
            result_type IS NULL
            OR result_type IN ('SUMMARY_CREATED', 'NO_EXTRACTABLE_TEXT', 'INSUFFICIENT_CONTENT')
        ),

    CONSTRAINT chk_summary_jobs_error_code
        CHECK (
            error_code IS NULL
            OR error_code IN (
                'UNSUPPORTED_FILE_TYPE',
                'INPUT_FILE_MISSING',
                'OCR_NOT_SUPPORTED',
                'EXTRACTION_FAILED',
                'DOCUMENT_TOO_LARGE_TO_PROCESS',
                'AI_PROVIDER_UNAVAILABLE',
                'AI_PROVIDER_RATE_LIMITED',
                'AI_PROCESSING_FAILED',
                'STORAGE_ERROR',
                'PROCESSING_TIMEOUT',
                'INTERNAL_ERROR'
            )
        ),

    CONSTRAINT chk_summary_jobs_selection_type
        CHECK (selection_type IN ('AUTO', 'MANUAL')),

    CONSTRAINT chk_summary_jobs_requested_mode
        CHECK (
            requested_mode IS NULL
            OR requested_mode IN ('STANDARD', 'DEEP_ANALYSIS', 'ENTERPRISE_LONG')
        ),

    CONSTRAINT chk_summary_jobs_selected_mode
        CHECK (
            selected_mode IS NULL
            OR selected_mode IN ('STANDARD', 'DEEP_ANALYSIS', 'ENTERPRISE_LONG')
        ),

    CONSTRAINT chk_summary_jobs_selected_ai_provider
        CHECK (
            selected_ai_provider IS NULL
            OR selected_ai_provider IN ('OPENAI', 'ANTHROPIC', 'GOOGLE_GEMINI')
        ),

    CONSTRAINT chk_summary_jobs_file_size_non_negative
        CHECK (file_size_bytes >= 0),

    CONSTRAINT chk_summary_jobs_attempts_valid
        CHECK (attempt_count >= 0 AND max_attempts > 0 AND attempt_count <= max_attempts),

    CONSTRAINT chk_summary_jobs_metrics_non_negative
        CHECK (
            (extracted_character_count IS NULL OR extracted_character_count >= 0)
            AND (extracted_word_count IS NULL OR extracted_word_count >= 0)
            AND (estimated_input_tokens IS NULL OR estimated_input_tokens >= 0)
            AND (estimated_output_tokens IS NULL OR estimated_output_tokens >= 0)
            AND (chunk_count IS NULL OR chunk_count >= 0)
            AND (ai_call_count IS NULL OR ai_call_count >= 0)
        ),

    CONSTRAINT chk_summary_jobs_completed_result_type
        CHECK (
            (status = 'COMPLETED' AND result_type IS NOT NULL)
            OR
            (status <> 'COMPLETED' AND result_type IS NULL)
        ),

    CONSTRAINT chk_summary_jobs_failed_error
        CHECK (
            (status = 'FAILED' AND error_code IS NOT NULL AND error_message IS NOT NULL)
            OR
            (status <> 'FAILED' AND error_code IS NULL AND error_message IS NULL)
        ),

    CONSTRAINT chk_summary_jobs_summary_text
        CHECK (
            (result_type = 'SUMMARY_CREATED' AND summary_text IS NOT NULL)
            OR
            (result_type IS DISTINCT FROM 'SUMMARY_CREATED' AND summary_text IS NULL)
        ),

    CONSTRAINT chk_summary_jobs_completed_timestamp
        CHECK (
            (status = 'COMPLETED' AND completed_at IS NOT NULL AND failed_at IS NULL)
            OR
            (status <> 'COMPLETED')
        ),

    CONSTRAINT chk_summary_jobs_failed_timestamp
        CHECK (
            (status = 'FAILED' AND failed_at IS NOT NULL AND completed_at IS NULL)
            OR
            (status <> 'FAILED')
        ),

    CONSTRAINT chk_summary_jobs_result_expires_at
        CHECK (
            (status IN ('COMPLETED', 'FAILED') AND result_expires_at IS NOT NULL)
            OR
            (status NOT IN ('COMPLETED', 'FAILED') AND result_expires_at IS NULL)
        ),

    CONSTRAINT chk_summary_jobs_processing_lock
        CHECK (
            (status = 'PROCESSING' AND processing_owner IS NOT NULL AND processing_lock_expires_at IS NOT NULL)
            OR
            (status <> 'PROCESSING' AND processing_owner IS NULL AND processing_lock_expires_at IS NULL)
        ),

    CONSTRAINT chk_summary_jobs_manual_requested_mode
        CHECK (
            (selection_type = 'MANUAL' AND requested_mode IS NOT NULL)
            OR
            (selection_type = 'AUTO' AND requested_mode IS NULL)
        )
);

CREATE INDEX idx_summary_jobs_status_created_at
ON summary_jobs (status, created_at);

CREATE INDEX idx_summary_jobs_processing_lock_expired
ON summary_jobs (processing_lock_expires_at)
WHERE status = 'PROCESSING';

CREATE INDEX idx_summary_jobs_storage_cleanup
ON summary_jobs (storage_expires_at)
WHERE storage_deleted_at IS NULL;

CREATE INDEX idx_summary_jobs_result_expires_at
ON summary_jobs (result_expires_at)
WHERE result_expires_at IS NOT NULL;

