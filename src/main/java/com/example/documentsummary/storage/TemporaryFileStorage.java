package com.example.documentsummary.storage;

import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.UUID;

public interface TemporaryFileStorage {

    StoredTemporaryFile store(UUID jobId, MultipartFile file);

    ProcessingInputFile prepareForProcessing(String bucket, String key);

    void delete(String bucket, String key);
}

