package com.example.documentsummary.api;

import com.example.documentsummary.ai.model.AiSummaryMode;
import com.example.documentsummary.api.dto.CreateSummaryResponse;
import com.example.documentsummary.application.DocumentSummarizationService;
import com.example.documentsummary.application.SubmitDocumentSummaryCommand;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.http.MediaType;

@RestController
@RequestMapping("/documents/summaries")
public class DocumentSummarizationController {

    private final DocumentSummarizationService documentSummarizationService;

    public DocumentSummarizationController(DocumentSummarizationService documentSummarizationService) {
        this.documentSummarizationService = documentSummarizationService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CreateSummaryResponse> submit(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "mode", required = false) AiSummaryMode requestedMode
    ) {
        var submitted = documentSummarizationService.submitForSummary(
                new SubmitDocumentSummaryCommand(file, requestedMode)
        );
        CreateSummaryResponse response = new CreateSummaryResponse(
                submitted.jobId(),
                submitted.status(),
                "/documents/summaries/jobs/" + submitted.jobId(),
                submitted.selectionType(),
                submitted.requestedMode()
        );
        return ResponseEntity.accepted().body(response);
    }
}

