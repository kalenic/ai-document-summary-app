# Real provider manual smoke test

This guide explains how to run the application against a **real** AI provider on your local machine. It is for **manual verification only**.

## Important safety notes

- **Automated tests never call real providers.** The normal `.\mvnw.cmd clean test` build uses fake AI only.
- **Never commit API keys.** Use environment variables or a local `.env` file that is git-ignored.
- **Default development uses fake AI.** Keep `app.ai.fake.enabled=true` for day-to-day work.
- **Real provider calls may cost money.** Use small documents and stop the app when finished.
- **Do not use large files** for smoke tests.
- Remove environment variables after manual testing if desired.

## Prerequisites

Postgres and Kafka are required. Start them with Docker Compose:

```powershell
docker compose up -d
```

Copy `.env.example` to `.env` locally if you want a file-based workflow (`.env` is git-ignored):

```powershell
Copy-Item .env.example .env
```

Fill in only the key for the provider you plan to test.

## Run with OpenAI

```powershell
$env:OPENAI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-openai-local"
```

This profile disables fake AI and enables **only** OpenAI.

## Run with Anthropic

```powershell
$env:ANTHROPIC_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-anthropic-local"
```

This profile disables fake AI and enables **only** Anthropic.

## Run with Gemini

```powershell
$env:GEMINI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-gemini-local"
```

`GEMINI_API_KEY` is preferred; `GOOGLE_API_KEY` is accepted as a fallback.

This profile disables fake AI and enables **only** Gemini. It uses `gemini-3.5-flash` with higher token limits for stronger local testing.

## Run with Gemini (free tier)

For free-tier Gemini smoke testing, use profile `real-gemini-free-local`:

```powershell
$env:GEMINI_API_KEY="your_key_here"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=real-gemini-free-local"
```

`GEMINI_API_KEY` is preferred; `GOOGLE_API_KEY` is accepted as a fallback.

This profile disables fake AI, enables **only** Gemini, and uses `gemini-3.1-flash-lite` with conservative token limits suited to free-tier smoke testing. The stronger `real-gemini-local` profile remains available separately.

If a provider returns **503 high demand**, the application may mark the job as `AI_PROVIDER_UNAVAILABLE`. That does not necessarily mean the API key or client wiring is wrong.

## Submit a small test document

Create a small text file that meets minimum content thresholds:

```powershell
@"
This is a small test document.
It has enough text to pass the minimum content threshold.
The purpose is to verify that the upload, outbox, Kafka worker, provider call, and status polling work end to end.
Add a few more sentences here so the document is not considered insufficient content by the application.
"@ | Set-Content -Encoding UTF8 .\smoke-test-document.txt
```

Upload it:

```powershell
curl.exe -F "file=@smoke-test-document.txt;type=text/plain" http://localhost:8080/documents/summaries
```

The response includes a job ID and a status URL. Poll job status (replace `<jobId>` with the returned ID):

```powershell
curl.exe http://localhost:8080/documents/summaries/jobs/<jobId>
```

Repeat until the job reaches a terminal state (`COMPLETED` or `FAILED`).

## Stop containers

When finished:

```powershell
docker compose down
```

## Safety checklist

- [ ] Using a dedicated local profile (`real-openai-local`, `real-anthropic-local`, `real-gemini-local`, or `real-gemini-free-local`)
- [ ] Fake AI is disabled for this run (`app.ai.fake.enabled=false` in the profile)
- [ ] Only one real provider is enabled
- [ ] API key is set via environment variable, not committed to git
- [ ] Small test document only
- [ ] Postgres and Kafka are running
- [ ] App stopped and env vars cleared when done (optional)

## Profiles summary

| Profile | Fake AI | Provider enabled |
|---------|---------|------------------|
| default / dev | on | none |
| `test` (automated tests) | on | none |
| `real-openai-local` | off | OpenAI only |
| `real-anthropic-local` | off | Anthropic only |
| `real-gemini-local` | off | Gemini only (`gemini-3.5-flash`) |
| `real-gemini-free-local` | off | Gemini only (`gemini-3.1-flash-lite`, free-tier limits) |
