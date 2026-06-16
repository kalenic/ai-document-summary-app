package com.example.documentsummary.api;

import com.example.documentsummary.job.SummaryJobRepository;
import com.example.documentsummary.job.model.SummaryJobStatus;
import com.example.documentsummary.outbox.OutboxEventRepository;
import com.example.documentsummary.outbox.model.OutboxEventStatus;
import com.example.documentsummary.support.PostgresIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class DocumentSummarizationControllerIntegrationTest extends PostgresIntegrationTest {

    @TempDir
    static Path tempStorageDir;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SummaryJobRepository summaryJobRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.local.root-directory", () -> tempStorageDir.toString());
    }

    @BeforeEach
    void cleanDatabase() {
        outboxEventRepository.deleteAll();
        summaryJobRepository.deleteAll();
    }

    @Test
    void postValidFileReturnsAccepted() throws Exception {
        var file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello world".getBytes());

        mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.selectionType").value("AUTO"))
                .andExpect(jsonPath("$.statusUrl").exists())
                .andExpect(jsonPath("$.jobId").exists());
    }

    @Test
    void validUploadCreatesPendingJob() throws Exception {
        var file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello world".getBytes());

        var result = mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isAccepted())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String jobIdString = body.replaceAll("(?s).*\"jobId\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        String nonNullJobIdString = Objects.requireNonNull(jobIdString, "jobIdString must not be null");
        UUID jobId = Objects.requireNonNull(UUID.fromString(nonNullJobIdString), "jobId must not be null");

        var job = summaryJobRepository.findById(jobId).orElseThrow();
        assertThat(job.getStatus()).isEqualTo(SummaryJobStatus.PENDING);
    }

    @Test
    void validUploadCreatesOutboxEvent() throws Exception {
        var file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello world".getBytes());

        mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isAccepted());

        var events = outboxEventRepository.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getStatus()).isEqualTo(OutboxEventStatus.PENDING);
    }

    @Test
    void emptyFileReturnsBadRequest() throws Exception {
        var file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);

        mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_FILE"));
    }

    @Test
    void unsupportedFileTypeReturnsUnsupportedMediaType() throws Exception {
        var file = new MockMultipartFile(
                "file",
                "data.bin",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                new byte[] {0x00, 0x01, 0x02, 0x03}
        );

        mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_UPLOAD_TYPE"));
    }

    @Test
    void getExistingJobReturnsOk() throws Exception {
        var file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello world".getBytes());

        var result = mockMvc.perform(multipart("/documents/summaries").file(file))
                .andExpect(status().isAccepted())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String jobId = body.replaceAll("(?s).*\"jobId\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/documents/summaries/jobs/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(jobId))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getMissingJobReturnsNotFound() throws Exception {
        UUID missing = UUID.randomUUID();

        mockMvc.perform(get("/documents/summaries/jobs/" + missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("JOB_NOT_FOUND"));
    }
}
