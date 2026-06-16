package com.example.documentsummary.api;

import com.example.documentsummary.api.dto.JobStatusResponse;
import com.example.documentsummary.api.mapper.JobStatusResponseMapper;
import com.example.documentsummary.job.SummaryJobService;
import com.example.documentsummary.job.view.JobStatusView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/documents/summaries/jobs")
public class SummaryJobController {

    private final SummaryJobService summaryJobService;
    private final JobStatusResponseMapper mapper;

    public SummaryJobController(SummaryJobService summaryJobService, JobStatusResponseMapper mapper) {
        this.summaryJobService = summaryJobService;
        this.mapper = mapper;
    }

    @GetMapping("/{jobId}")
    public JobStatusResponse getJobStatus(@PathVariable UUID jobId) {
        JobStatusView view = summaryJobService.getJobStatus(jobId);
        return mapper.map(view);
    }
}

