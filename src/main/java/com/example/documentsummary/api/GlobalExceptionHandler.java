package com.example.documentsummary.api;

import com.example.documentsummary.api.dto.ApiErrorResponse;
import com.example.documentsummary.application.exception.EmptyFileException;
import com.example.documentsummary.application.exception.FileTooLargeException;
import com.example.documentsummary.application.exception.MissingFileException;
import com.example.documentsummary.application.exception.RateLimitExceededException;
import com.example.documentsummary.application.exception.SystemNotAcceptingJobsException;
import com.example.documentsummary.application.exception.UnsupportedUploadTypeException;
import com.example.documentsummary.job.JobNotFoundException;
import com.example.documentsummary.storage.exception.TemporaryStorageUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.Clock;
import java.util.Objects;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @ExceptionHandler(MissingFileException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingFile(MissingFileException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("MISSING_FILE", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(EmptyFileException.class)
    public ResponseEntity<ApiErrorResponse> handleEmptyFile(EmptyFileException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("EMPTY_FILE", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(UnsupportedUploadTypeException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedUploadType(UnsupportedUploadTypeException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(new ApiErrorResponse("UNSUPPORTED_UPLOAD_TYPE", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(FileTooLargeException.class)
    public ResponseEntity<ApiErrorResponse> handleFileTooLarge(FileTooLargeException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ApiErrorResponse("FILE_TOO_LARGE", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimited(RateLimitExceededException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .body(new ApiErrorResponse("RATE_LIMIT_EXCEEDED", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(SystemNotAcceptingJobsException.class)
    public ResponseEntity<ApiErrorResponse> handleSystemNotAcceptingJobs(SystemNotAcceptingJobsException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiErrorResponse("SYSTEM_NOT_ACCEPTING_JOBS", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(TemporaryStorageUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> handleTemporaryStorageUnavailable(TemporaryStorageUnavailableException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiErrorResponse("TEMPORARY_STORAGE_UNAVAILABLE", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(JobNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleJobNotFound(JobNotFoundException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse("JOB_NOT_FOUND", ex.getMessage(), clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidMode(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        // Primarily maps invalid enum value for the `mode` request parameter.
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse("INVALID_MODE", "Invalid mode", clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ApiErrorResponse("FILE_TOO_LARGE", "File too large", clock.instant(), request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiErrorResponse("INTERNAL_ERROR", "Unexpected internal error", clock.instant(), request.getRequestURI()));
    }
}

