# Document Summary App

## Overview

Document Summary App is a Spring Boot backend for **asynchronous AI document summarization**.

The client uploads a document. The application creates a summary job, stores the upload temporarily, and returns immediately with a job ID. Processing happens in the background: text is extracted and normalized, the document is evaluated against content and size limits, chunked when needed, and sent to a configured AI provider. The final summary and job metadata are stored temporarily and can be fetched by polling the job status endpoint.

The application is intentionally designed as a **modular monolith**—one deployable service with clear internal boundaries (API, jobs, outbox, worker, extraction, AI adapters)—not a microservices architecture.

## Key Features

- Async-only upload flow (202 Accepted + job ID)
- PostgreSQL-backed job state
- Transactional outbox pattern
- Kafka-based background processing
- Temporary local file storage
- Text extraction and normalization
- Leading BOM cleanup for uploaded text files
- Minimum-content handling (no extractable text / insufficient content)
- Processing limit checks (file size, pages, tokens, chunks, duration)
- Paragraph-aware chunking for large documents
- AI provider abstraction with profile-based routing
- Fake local AI client for development and automated tests
- Real OpenAI, Anthropic, and Gemini profiles for manual smoke testing
- Gemini free-tier smoke-test profile (`real-gemini-free-local`)
- Provider token usage tracking (reported, estimated, mixed, or missing)
- Safe client-facing error messages
- Internal provider diagnostics with classified failure reasons
- Maintenance schedulers for stale job recovery and data cleanup
- Cleanup of expired summaries, temporary files, and old outbox events

## Architecture

Major components:

| Layer / component | Responsibility |
|---|---|
| Controller layer | HTTP upload and job status APIs |
| Application/service layer | Upload validation, job submission orchestration |
| Summary job service | Job lifecycle, claiming, completion, failure |
| Outbox service | Durable event recording and publishing coordination |
| Outbox Kafka publisher | Reads outbox rows and publishes to Kafka |
| Kafka worker | Consumes job events and runs summarization |
| Temporary file storage | Stores uploaded input files until processing finishes |
| Document extractors | PDF, DOCX, TXT, image detection |
| Text normalizer | Normalizes extracted text (including BOM removal) |
| Content metrics / token estimator | Character/word/token estimates |
| Chunker | Paragraph-aware splitting for large documents |
| AI processing plan factory | Selects profile and chunking plan from metrics |
| AI client router | Routes to the correct provider adapter |
| Provider adapters | OpenAI, Anthropic, Gemini HTTP clients |
| Summary persistence | Stores final summary and metadata in PostgreSQL |
| Maintenance schedulers | Stale processing recovery, TTL cleanup, outbox cleanup |

```
Client
  |
  | POST /documents/summaries
  v
Controller
  |
  v
Summary Job Service ----> PostgreSQL summary_jobs
  |
  v
Outbox Event -----------> PostgreSQL outbox_events
  |
  v
Outbox Publisher -------> Kafka
  |
  v
Worker
  |
  +--> Temp File Storage
  +--> Extractor / Normalizer / Metrics / Chunker
  +--> AI Client Router
  +--> Provider Adapter
  +--> Summary Job Service
```

## Request Lifecycle

1. Client uploads a multipart file (optional `mode` query parameter for manual mode selection).
2. API validates cheap request constraints (file present, supported upload type, size limits, rate limits).
3. File is stored in temporary local storage.
4. Job is created in `PENDING` status.
5. Outbox event is created in the **same database transaction** as the job.
6. API returns **202 Accepted** with `jobId` and `statusUrl`.
7. Outbox publisher publishes the event to Kafka (with retry/backoff).
8. Worker consumes the message and claims the job, marking it `PROCESSING`.
9. Worker loads the temporary input file.
10. Worker extracts text (PDF, DOCX, TXT, or image detection).
11. Worker normalizes text, including leading BOM removal.
12. Worker computes content metrics and token estimates.
13. Worker handles edge cases: no text, insufficient content, OCR-required documents, or documents exceeding processing limits.
14. Worker chunks the document when needed using paragraph-aware chunking.
15. Worker selects an AI profile and calls the configured provider (or fake client in default dev mode).
16. Worker stores the final summary, selected provider/model, token usage, and result metadata.
17. Temporary input file is deleted after terminal job completion.
18. Client polls the status endpoint and receives `COMPLETED` or `FAILED`.

Failed jobs are returned through the **job status response** with a safe error object. Polling does not turn into HTTP 500 for processing failures—the job record carries the failure state.

## Technology Stack

- Java 21
- Spring Boot 3.5.x
- Spring Web MVC
- Spring Data JPA / Hibernate
- PostgreSQL 17
- Flyway
- Apache Kafka (via Spring Kafka)
- Docker Compose (PostgreSQL, Zookeeper, Kafka)
- PDFBox
- Apache POI
- Apache Tika
- JUnit 5
- Testcontainers (PostgreSQL for integration tests)
- Maven

## Supported Document Processing

| Type | Support in v1 |
|---|---|
| Plain text (`.txt`) | Full text extraction |
| PDF | Text extraction via PDFBox; scanned/image-only PDFs may require OCR |
| DOCX | Text extraction via Apache POI |
| Images (PNG, JPEG, etc.) | Detected and handled safely |
| Other / unknown types | Rejected with `UNSUPPORTED_FILE_TYPE` |

**v1 limitation:** OCR is **not** supported. Image-only uploads and documents that require OCR (including scanned PDFs with no extractable text) fail safely with `OCR_NOT_SUPPORTED` and a client-safe message such as *"OCR is not supported for this file"*.

Extracted text, chunks, prompts, and intermediate summaries are **not persisted**—only the final job outcome and summary (when created) are stored for a limited TTL.

## AI Provider Profiles

The application chooses from **enabled AI profiles at startup**. Provider and model selection is **deployment/profile-level**, not user-selectable per request beyond the optional user-facing mode (`STANDARD`, `DEEP_ANALYSIS`, or `ENTERPRISE_LONG`).

| Profile | Purpose |
|---|---|
| Default (no extra profile) | Fake AI client enabled; safe local development and automated tests |
| `real-openai-local` | Real OpenAI only |
| `real-anthropic-local` | Real Anthropic only (e.g. `claude-sonnet-4-6`) |
| `real-gemini-local` | Real Gemini with stronger limits (e.g. `gemini-3.5-flash`) |
| `real-gemini-free-local` | Real Gemini free-tier smoke testing (`gemini-3.1-flash-lite`) |

When no `mode` query parameter is supplied, selection type is **AUTO** (default). Supply `?mode=STANDARD` or `?mode=DEEP_ANALYSIS` for manual mode selection when supported by enabled profiles.

OpenAI and Anthropic usually require paid API billing/credits. The Gemini free-tier profile was added for safer real-provider smoke testing with conservative token limits.

### Run with default fake AI (local development)

```powershell
docker compose up -d
.\mvnw.cmd spring-boot:run
```

### Run with real providers (manual smoke testing only)

Set the API key via environment variable—**never commit keys to source control**.

**Gemini free tier:**

```powershell
$env:GEMINI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-gemini-free-local"
```

**OpenAI:**

```powershell
$env:OPENAI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-openai-local"
```

**Anthropic:**

```powershell
$env:ANTHROPIC_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-anthropic-local"
```

**Gemini (stronger local profile):**

```powershell
$env:GEMINI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-gemini-local"
```

See also [`docs/real-provider-smoke-test.md`](docs/real-provider-smoke-test.md) for detailed manual smoke-test steps.

## Running Locally

### Prerequisites

- Java 21
- Docker (for PostgreSQL and Kafka)

### Start infrastructure

```powershell
docker compose up -d
docker compose ps
```

The local Docker PostgreSQL instance is exposed on **`localhost:5433`** to avoid conflicts with a native PostgreSQL installation on port 5432. Kafka is available on **`localhost:9092`**.

### Start the application

```powershell
.\mvnw.cmd spring-boot:run
```

### Health check

```powershell
curl.exe http://localhost:8080/actuator/health
```

### Shutdown infrastructure

```powershell
docker compose down
```

## Running Tests

Automated tests use the **fake AI client** and do not call real providers.

```powershell
.\mvnw.cmd clean test
```

**Expected:** `BUILD SUCCESS` with **456 tests passing**.

Integration tests use Testcontainers to run PostgreSQL 17 in Docker.

## API Usage

### Submit a document for summarization

```powershell
curl.exe -X POST http://localhost:8080/documents/summaries `
  -F "file=@sample.txt"
```

Optional manual mode:

```powershell
curl.exe -X POST "http://localhost:8080/documents/summaries?mode=STANDARD" `
  -F "file=@sample.txt"
```

**Example response (202 Accepted):**

```json
{
  "jobId": "00000000-0000-0000-0000-000000000000",
  "status": "PENDING",
  "statusUrl": "/documents/summaries/jobs/00000000-0000-0000-0000-000000000000",
  "selectionType": "AUTO",
  "requestedMode": null
}
```

### Poll job status

```powershell
curl.exe http://localhost:8080/documents/summaries/jobs/00000000-0000-0000-0000-000000000000
```

**Example completed response:**

```json
{
  "jobId": "00000000-0000-0000-0000-000000000000",
  "status": "COMPLETED",
  "resultType": "SUMMARY_CREATED",
  "summary": "This document discusses ...",
  "error": null,
  "selectionType": "AUTO",
  "requestedMode": null,
  "selectedMode": "STANDARD",
  "selectedProvider": "OPENAI",
  "selectedModel": "gpt-4o-mini",
  "createdAt": "2026-01-01T12:00:00Z",
  "completedAt": "2026-01-01T12:00:05Z",
  "failedAt": null,
  "resultExpiresAt": "2026-01-02T12:00:05Z"
}
```

**Example failed response:**

```json
{
  "jobId": "00000000-0000-0000-0000-000000000000",
  "status": "FAILED",
  "resultType": null,
  "summary": null,
  "error": {
    "code": "AI_PROVIDER_UNAVAILABLE",
    "message": "The AI provider is temporarily unavailable."
  },
  "selectionType": "AUTO",
  "requestedMode": null,
  "selectedMode": null,
  "selectedProvider": null,
  "selectedModel": null,
  "createdAt": "2026-01-01T12:00:00Z",
  "completedAt": null,
  "failedAt": "2026-01-01T12:00:03Z",
  "resultExpiresAt": null
}
```

Replace placeholder UUIDs with the `jobId` returned from the upload response.

## Job Status Model

### Status values

| Status | Meaning |
|---|---|
| `PENDING` | Job created; waiting for worker |
| `PROCESSING` | Worker claimed the job |
| `COMPLETED` | Terminal success (may or may not include a summary) |
| `FAILED` | Terminal failure with safe error code/message |

### Result types (completed jobs)

| Result type | Meaning |
|---|---|
| `SUMMARY_CREATED` | AI summary generated; `summary` field is populated |
| `NO_EXTRACTABLE_TEXT` | No usable text could be extracted |
| `INSUFFICIENT_CONTENT` | Text exists but does not meet minimum summarization thresholds |

### Error codes (failed jobs)

Examples include `UNSUPPORTED_FILE_TYPE`, `OCR_NOT_SUPPORTED`, `DOCUMENT_TOO_LARGE_TO_PROCESS`, `AI_PROVIDER_UNAVAILABLE`, `AI_PROVIDER_RATE_LIMITED`, `AI_PROCESSING_FAILED`, `PROCESSING_TIMEOUT`, and `INTERNAL_ERROR`. Clients receive stable codes and safe messages—not raw provider responses.

## Error Handling

Design principles:

- Provider raw responses are **not** exposed to clients.
- API keys, prompts, extracted document text, and summaries are **not logged**.
- Provider diagnostics log **safe operational metadata** only: provider, model, HTTP status, classified reason, exception type.

Internal provider failure classification (Phase 4 diagnostics):

| Reason | Typical meaning |
|---|---|
| `CLIENT_NOT_CONFIGURED` | No registered client supports the selected provider |
| `PROVIDER_UNAVAILABLE` | Provider client exists but provider returned unavailable/auth/5xx-style failure |
| `PROVIDER_RATE_LIMITED` | HTTP 429 / rate limit |
| `PROVIDER_UNEXPECTED_RESPONSE` | Invalid, blank, or blocked provider response |
| `AUTHENTICATION_OR_PERMISSION_FAILED` | Auth or permission failure from provider |
| `PROVIDER_BAD_REQUEST` | Provider rejected the request payload |
| `UNKNOWN` | Unclassified provider failure |

Client-visible messages distinguish router misconfiguration (*"No AI client is available for the selected provider."*) from transient provider failures (*"The AI provider is temporarily unavailable."*) and unexpected responses (*"The AI provider returned an invalid response."*).

## Reliability Design

- **Transactional outbox** ensures a job creation event is not lost after the job row is committed.
- **Kafka worker processing** is designed to be safe under redelivery: job claiming is conditional on current state.
- Jobs are claimed with **processing locks** and a lock timeout; stale jobs can be recovered by maintenance schedulers.
- Outbox publishing uses **retry/backoff** and stale publishing recovery.
- Kafka listener **ack-mode is record-based**; duplicate messages are tolerated because claiming is idempotent at the job level.
- **Cleanup jobs** remove expired summaries, orphaned temporary files, and old outbox events.

## Cleanup and Retention

| Data | Retention behavior |
|---|---|
| Uploaded input files | Temporary; deleted after terminal job completion |
| Extracted text | Not persisted |
| Chunks / prompts / chunk summaries | Not persisted |
| Final summaries | Stored with TTL (default 24h for completed results) |
| Failed job metadata | Stored with TTL (default 24h) |
| Outbox events | Published events cleaned after 72h; failed events after 7d |

Maintenance schedulers run on configurable intervals for stale processing recovery, storage cleanup, expired result cleanup, and outbox cleanup.

## Security and Privacy Notes

- **Do not commit API keys.** Use environment variables (or a local git-ignored `.env` file).
- Do not log raw prompts, extracted document text, summaries, or provider raw bodies.
- Final summaries are stored only for a limited TTL.
- Uploaded files are deleted after processing completes.
- The API has no authentication in v1—treat local/dev deployments accordingly.

## Smoke Testing

Manual end-to-end verification has been performed with:

- **Fake local smoke test:** default profile, small text upload, poll until `COMPLETED`, verify DB job row and outbox event `PUBLISHED`.
- **Gemini free-tier smoke test:** `real-gemini-free-local` profile with `GEMINI_API_KEY`, small text upload, verify `selectedProvider=GOOGLE_GEMINI`, `selectedModel=gemini-3.1-flash-lite`, and provider-reported token usage when available.

Suggested fake-local flow:

1. `docker compose up -d`
2. `.\mvnw.cmd spring-boot:run`
3. Upload a small `.txt` file meeting minimum content thresholds.
4. Poll until `status` is `COMPLETED` or `FAILED`.
5. Optionally verify `summary_jobs` and `outbox_events` in PostgreSQL.

If a real provider returns **503 high demand** or similar transient errors, the job may fail with `AI_PROVIDER_UNAVAILABLE`. That does **not** necessarily mean application wiring or the API key is wrong.

## Future Improvements

These are **not implemented** in the current version:

- OCR support for scanned/image-only documents
- Progress reporting (percentage / stage updates)
- Webhooks or Server-Sent Events instead of polling
- User authentication and authorization
- Per-user job ownership and quotas
- Cloud/object storage instead of local temporary storage
- Provider fallback policies when a provider is unavailable
- Cost controls and per-provider quotas
- Production-grade observability (metrics, tracing, dashboards)
- Deployment packaging (containers, Helm, CI/CD templates)
