ALTER TABLE summary_jobs
    ADD COLUMN ai_input_tokens INTEGER,
    ADD COLUMN ai_output_tokens INTEGER,
    ADD COLUMN ai_total_tokens INTEGER,
    ADD COLUMN ai_token_usage_source VARCHAR(30);

ALTER TABLE summary_jobs
    ADD CONSTRAINT chk_summary_jobs_ai_token_usage_non_negative
    CHECK (
        (ai_input_tokens IS NULL OR ai_input_tokens >= 0)
        AND (ai_output_tokens IS NULL OR ai_output_tokens >= 0)
        AND (ai_total_tokens IS NULL OR ai_total_tokens >= 0)
    );

ALTER TABLE summary_jobs
    ADD CONSTRAINT chk_summary_jobs_ai_token_usage_source
    CHECK (
        ai_token_usage_source IS NULL
        OR ai_token_usage_source IN ('PROVIDER_REPORTED', 'ESTIMATED', 'MIXED', 'MISSING')
    );

ALTER TABLE summary_jobs
    ADD CONSTRAINT chk_summary_jobs_ai_token_usage_complete
    CHECK (
        (
            ai_input_tokens IS NULL
            AND ai_output_tokens IS NULL
            AND ai_total_tokens IS NULL
            AND ai_token_usage_source IS NULL
        )
        OR
        (
            ai_input_tokens IS NOT NULL
            AND ai_output_tokens IS NOT NULL
            AND ai_total_tokens IS NOT NULL
            AND ai_token_usage_source IS NOT NULL
            AND ai_total_tokens >= ai_input_tokens + ai_output_tokens
        )
    );
