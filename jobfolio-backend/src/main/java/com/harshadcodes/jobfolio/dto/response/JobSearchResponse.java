package com.harshadcodes.jobfolio.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class JobSearchResponse {

    private int count;
    private List<JobResponse> jobs;

    // Sources that failed or timed out; empty when everything worked
    private List<String> failedSources = new ArrayList<>();
}