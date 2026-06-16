package com.example.documentsummary.application.exception;

public class SystemNotAcceptingJobsException extends RuntimeException {
    public SystemNotAcceptingJobsException() {
        super("System is not accepting new jobs");
    }
}

