package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.response.EmailContent;
import com.harshadcodes.jobfolio.dto.response.JobEmailAnalysisDto;
import com.harshadcodes.jobfolio.entity.Application;
import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.entity.EmailConnection;
import com.harshadcodes.jobfolio.entity.EmailProcessingStatus;
import com.harshadcodes.jobfolio.entity.ProcessedGmailMessage;
import com.harshadcodes.jobfolio.exception.AiAnalysisException;
import com.harshadcodes.jobfolio.exception.DuplicateApplicationException;
import com.harshadcodes.jobfolio.exception.InvalidStatusTransitionException;
import com.harshadcodes.jobfolio.repository.ProcessedGmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobEmailDecisionService {

    private static final Logger log = LoggerFactory.getLogger(JobEmailDecisionService.class);
    private static final int MAX_AI_RETRIES = 3;

    private final JobEmailAnalyzer jobEmailAnalyzer;
    private final EmailMatchingService emailMatchingService;
    private final ApplicationService applicationService;
    private final ApplicationStatusService applicationStatusService;
    private final ProcessedGmailMessageRepository processedGmailMessageRepository;

    @Value("${jobfolio.ai.classifier.auto-process-threshold:0.85}")
    private double autoProcessThreshold;

    /**
     * @return false if the AI call itself failed, so the caller can stop
     *         sending more work to Groq during this sync run
     */
    public boolean processEmail(EmailConnection connection, EmailContent email) {
        Long userId = connection.getUserId();

        // Reuse an existing row (e.g. a RETRYABLE one) instead of inserting a duplicate
        ProcessedGmailMessage record = processedGmailMessageRepository
                .findByEmailConnectionIdAndGmailMessageId(connection.getId(), email.messageId())
                .orElseGet(ProcessedGmailMessage::new);

        record.setEmailConnectionId(connection.getId());
        record.setGmailMessageId(email.messageId());
        record.setEmailSubject(email.subject());

        JobEmailAnalysisDto analysis;
        try {
            analysis = jobEmailAnalyzer.analyzeOrThrow(email);
        } catch (AiAnalysisException e) {
            int attempts = record.getRetryCount() + 1;
            record.setRetryCount(attempts);
            record.setProcessingStatus(attempts >= MAX_AI_RETRIES
                    ? EmailProcessingStatus.FAILED
                    : EmailProcessingStatus.RETRYABLE);
            processedGmailMessageRepository.save(record);
            return false;
        }

        record.setDetectedEventType(analysis.eventType() != null ? analysis.eventType().name() : null);
        record.setDetectedCompany(analysis.company());
        record.setDetectedJobTitle(analysis.jobTitle());
        record.setDetectedStatus(analysis.applicationStatus() != null ? analysis.applicationStatus().name() : null);
        record.setConfidence(analysis.confidence());

        try {
            if (analysis.eventType() == null) {
                record.setProcessingStatus(EmailProcessingStatus.REVIEW_REQUIRED);
            } else {
                switch (analysis.eventType()) {
                    case NOT_JOB_RELATED -> record.setProcessingStatus(EmailProcessingStatus.NOT_JOB);
                    case NEW_APPLICATION -> handleNewApplication(userId, email, analysis, record);
                    case STATUS_UPDATE -> handleStatusUpdate(userId, analysis, record);
                }
            }
        } catch (Exception e) {
            log.error("Decision logic failed for message {}: {}", email.messageId(), e.getMessage());
            record.setProcessingStatus(EmailProcessingStatus.FAILED);
        }

        processedGmailMessageRepository.save(record);
        return true;
    }

    private void handleNewApplication(Long userId, EmailContent email, JobEmailAnalysisDto analysis,
                                      ProcessedGmailMessage record) {
        boolean hasRequiredFields = analysis.company() != null && !analysis.company().isBlank()
                && analysis.jobTitle() != null && !analysis.jobTitle().isBlank();

        // The sender check lives in Java on purpose: the AI never decides what to trust
        boolean trustedSender = isTrustedPlatformSender(email.from());
        boolean confidentEnough = analysis.confidence() >= autoProcessThreshold;

        if (!hasRequiredFields || !trustedSender || !confidentEnough) {
            record.setProcessingStatus(EmailProcessingStatus.REVIEW_REQUIRED);
            return;
        }

        try {
            Application created = applicationService.createApplicationForUser(
                    userId, analysis.jobTitle(), analysis.company(), null, analysis.location(),
                    analysis.applicationSource() != null ? analysis.applicationSource() : "AI-detected",
                    "EMAIL_SYNC");

            record.setProcessingStatus(EmailProcessingStatus.COMPLETED);
            record.setLinkedApplicationId(created.getId());
            log.info("Auto-created application {} from AI-detected new application email", created.getId());

        } catch (DuplicateApplicationException alreadyTracked) {
            record.setProcessingStatus(EmailProcessingStatus.COMPLETED);
        }
    }

    private void handleStatusUpdate(Long userId, JobEmailAnalysisDto analysis, ProcessedGmailMessage record) {
        if (analysis.applicationStatus() == null || analysis.confidence() < autoProcessThreshold) {
            record.setProcessingStatus(EmailProcessingStatus.REVIEW_REQUIRED);
            return;
        }

        EmailMatchingService.AiMatchResult matchResult =
                emailMatchingService.matchByCompanyAndTitle(userId, analysis.company(), analysis.jobTitle());

        if (matchResult.outcome() != EmailMatchingService.MatchOutcome.MATCHED) {
            record.setProcessingStatus(EmailProcessingStatus.REVIEW_REQUIRED);
            return;
        }

        Application matched = matchResult.matchedApplication();
        record.setLinkedApplicationId(matched.getId());

        // Sub-phase I: an older/stale email must not pull an application backwards
        if (stageRank(analysis.applicationStatus()) < stageRank(matched.getStatus())) {
            log.info("Ignored stale email: {} would move application {} backwards from {}",
                    analysis.applicationStatus(), matched.getId(), matched.getStatus());
            record.setProcessingStatus(EmailProcessingStatus.COMPLETED);
            return;
        }

        try {
            applicationStatusService.changeStatusForUser(
                    matched.getId(), userId, analysis.applicationStatus(), "EMAIL_SYNC");
            log.info("Auto-updated application {} to {} via AI email analysis",
                    matched.getId(), analysis.applicationStatus());
        } catch (InvalidStatusTransitionException alreadyThere) {
            // already at this status or terminal: nothing to do
        }

        record.setProcessingStatus(EmailProcessingStatus.COMPLETED);
    }

    private int stageRank(ApplicationStatus status) {
        return switch (status) {
            case APPLIED -> 0;
            case RECEIVED -> 1;
            case ASSESSMENT -> 2;
            case INTERVIEW -> 3;
            case OFFER -> 4;
            case ACCEPTED, REJECTED -> 5;
            default -> 0;
        };
    }

    private boolean isTrustedPlatformSender(String from) {
        if (from == null) return false;
        String lower = from.toLowerCase();
        return lower.contains("linkedin.com") || lower.contains("indeed.com");
    }
}