package com.harshadcodes.jobfolio.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "processed_gmail_messages")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedGmailMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long emailConnectionId;
    private String gmailMessageId;

    @Enumerated(EnumType.STRING)
    private EmailProcessingStatus processingStatus = EmailProcessingStatus.COMPLETED;

    private String detectedEventType;
    private String detectedCompany;
    private String detectedJobTitle;
    private String detectedStatus;
    private Double confidence;
    private Long linkedApplicationId;
    private String emailSubject;
    private LocalDateTime resolvedAt;
    private int retryCount = 0;

    private LocalDateTime processedAt = LocalDateTime.now();

    // Custom setters keep long values from overflowing the VARCHAR columns
    public void setEmailSubject(String emailSubject) {
        this.emailSubject = cut(emailSubject, 500);
    }

    public void setDetectedCompany(String detectedCompany) {
        this.detectedCompany = cut(detectedCompany, 200);
    }

    public void setDetectedJobTitle(String detectedJobTitle) {
        this.detectedJobTitle = cut(detectedJobTitle, 200);
    }

    private static String cut(String s, int max) {
        return (s != null && s.length() > max) ? s.substring(0, max) : s;
    }
}