package com.harshadcodes.jobfolio.controller;

import com.harshadcodes.jobfolio.dto.request.JobSearchRequest;
import com.harshadcodes.jobfolio.dto.request.UnlockJobSearchRequest;
import com.harshadcodes.jobfolio.dto.response.JobSearchAccessResponse;
import com.harshadcodes.jobfolio.dto.response.JobSearchResponse;
import com.harshadcodes.jobfolio.service.JobSearchAccessService;
import com.harshadcodes.jobfolio.service.JobSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobSearchService jobSearchService;
    private final JobSearchAccessService accessService;

    @PostMapping("/search")
    public ResponseEntity<JobSearchResponse> search(@Valid @RequestBody JobSearchRequest request) {
        return ResponseEntity.ok(jobSearchService.searchJobs(request));
    }

    @GetMapping("/access")
    public ResponseEntity<JobSearchAccessResponse> access() {
        return ResponseEntity.ok(new JobSearchAccessResponse(
                accessService.isUnlocked(), accessService.isGateEnabled()));
    }

    @PostMapping("/unlock")
    public ResponseEntity<JobSearchAccessResponse> unlock(@Valid @RequestBody UnlockJobSearchRequest request) {
        accessService.unlock(request.code());
        return ResponseEntity.ok(new JobSearchAccessResponse(
                accessService.isUnlocked(), accessService.isGateEnabled()));
    }
}