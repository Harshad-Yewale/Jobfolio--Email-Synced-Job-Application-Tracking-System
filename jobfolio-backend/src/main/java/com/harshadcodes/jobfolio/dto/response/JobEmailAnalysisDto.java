package com.harshadcodes.jobfolio.dto.response;

import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.entity.JobEmailEventType;

import java.time.LocalDate;
import java.time.LocalTime;

public record JobEmailAnalysisDto(
        JobEmailEventType eventType,
        String company,
        String jobTitle,
        ApplicationStatus applicationStatus,
        String applicationSource,
        String location,
        LocalDate interviewDate,
        LocalTime interviewTime,
        LocalDate assessmentDeadline,
        String summary,
        double confidence
) {}