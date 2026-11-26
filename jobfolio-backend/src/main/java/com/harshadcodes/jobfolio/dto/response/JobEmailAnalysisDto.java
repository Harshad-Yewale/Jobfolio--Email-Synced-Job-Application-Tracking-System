package com.harshadcodes.jobfolio.dto.response;

import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.entity.JobEmailEventType;

public record JobEmailAnalysisDto(
        JobEmailEventType eventType,
        String company,
        String jobTitle,
        ApplicationStatus applicationStatus,
        String applicationSource,
        String location,
        String interviewDate,
        String interviewTime,
        String assessmentDeadline,
        String summary,
        double confidence
) {}