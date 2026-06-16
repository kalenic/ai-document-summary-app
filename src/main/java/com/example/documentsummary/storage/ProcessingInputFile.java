package com.example.documentsummary.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public record ProcessingInputFile(
        Path path,
        String bucket,
        String key
) implements AutoCloseable {

    @Override
    public void close() {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Best-effort cleanup; worker should continue.
        }
    }
}

