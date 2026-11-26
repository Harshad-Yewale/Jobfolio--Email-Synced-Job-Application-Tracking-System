package com.harshadcodes.jobfolio.dto.request;

import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.entity.ReviewDecision;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ResolveReviewRequest {

    @NotNull(message = "Decision is required")
    private ReviewDecision decision;

    private Long applicationId;     // LINK_EXISTING
    private String company;         // CREATE_APPLICATION (falls back to what the AI detected)
    private String jobTitle;
    private ApplicationStatus status;
    private String location;
    private String source;
}