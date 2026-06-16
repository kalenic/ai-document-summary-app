package com.example.documentsummary.storage.local;

import com.example.documentsummary.config.StorageProperties;
import com.example.documentsummary.storage.ProcessingInputFile;
import com.example.documentsummary.storage.StoredTemporaryFile;
import com.example.documentsummary.storage.TemporaryFileStorage;
import com.example.documentsummary.storage.exception.InputFileMissingException;
import com.example.documentsummary.storage.exception.TemporaryStorageUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Component
public class LocalTemporaryFileStorage implements TemporaryFileStorage {

    private static final String LOCAL_BUCKET = "local";

    private final Path rootDirectory;
    private final java.time.Duration ttl;
    private final Clock clock;

    public LocalTemporaryFileStorage(StorageProperties storageProperties, Clock clock) throws IOException {
        this.rootDirectory = Path.of(storageProperties.local().rootDirectory());
        this.ttl = storageProperties.temporary().ttl();
        this.clock = clock;
        Files.createDirectories(rootDirectory);
    }

    @Override
    public StoredTemporaryFile store(UUID jobId, MultipartFile file) {
        String key = storageKey(jobId);
        Instant expiresAt = clock.instant().plus(ttl);

        Path target = resolveDurablePath(LOCAL_BUCKET, key);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new TemporaryStorageUnavailableException("Temporary storage unavailable", e);
        }

        return new StoredTemporaryFile(LOCAL_BUCKET, key, expiresAt);
    }

    @Override
    public ProcessingInputFile prepareForProcessing(String bucket, String key) {
        Path source = resolveDurablePath(bucket, key);
        if (!Files.exists(source)) {
            throw new InputFileMissingException("Durable temporary file missing");
        }

        try {
            String fileName = source.getFileName().toString();
            String suffix = fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.')) : "";
            Path working = Files.createTempFile("summary-job-", suffix);
            Files.copy(source, working, StandardCopyOption.REPLACE_EXISTING);
            return new ProcessingInputFile(working, bucket, key);
        } catch (IOException e) {
            throw new TemporaryStorageUnavailableException("Could not prepare input file for processing", e);
        }
    }

    @Override
    public void delete(String bucket, String key) {
        Path target = resolveDurablePath(bucket, key);
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new TemporaryStorageUnavailableException("Could not delete durable temporary file", e);
        }
    }

    private Path resolveDurablePath(String bucket, String key) {
        // key is treated as a relative path, e.g. summary-jobs/{jobId}/input
        return rootDirectory.resolve(bucket).resolve(key);
    }

    private String storageKey(UUID jobId) {
        return "summary-jobs/" + jobId + "/input";
    }
}

