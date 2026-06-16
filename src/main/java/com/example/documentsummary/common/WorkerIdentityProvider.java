package com.example.documentsummary.common;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class WorkerIdentityProvider {

    private final String workerId;

    public WorkerIdentityProvider() {
        // Stable for the lifetime of this app instance.
        this.workerId = UUID.randomUUID().toString();
    }

    public String workerId() {
        return workerId;
    }
}

