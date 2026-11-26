package com.harshadcodes.jobfolio.dto.response;

import com.harshadcodes.jobfolio.entity.ProcessedGmailMessage;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class ReviewItemResponse {
    private Long id;
    private String emailSubject;
    private String detectedEventType;
    private String detectedCompany;
    private String detectedJobTitle;
    private String detectedStatus;
    private Double confidence;
    private LocalDateTime processedAt;

    public static ReviewItemResponse from(ProcessedGmailMessage m) {
        return new ReviewItemResponse(
                m.getId(), m.getEmailSubject(), m.getDetectedEventType(), m.getDetectedCompany(),
                m.getDetectedJobTitle(), m.getDetectedStatus(), m.getConfidence(), m.getProcessedAt()
        );
    }
}