package com.harshadcodes.jobfolio.scheduler;

import com.harshadcodes.jobfolio.dto.response.EmailContent;
import com.harshadcodes.jobfolio.dto.response.GmailMessageDto;
import com.harshadcodes.jobfolio.entity.EmailConnection;
import com.harshadcodes.jobfolio.entity.EmailProcessingStatus;
import com.harshadcodes.jobfolio.entity.ProcessedGmailMessage;
import com.harshadcodes.jobfolio.repository.EmailConnectionRepository;
import com.harshadcodes.jobfolio.repository.ProcessedGmailMessageRepository;
import com.harshadcodes.jobfolio.service.ApplicationStatusService;
import com.harshadcodes.jobfolio.service.EmailClassifier;
import com.harshadcodes.jobfolio.service.EmailMatchingService;
import com.harshadcodes.jobfolio.service.GmailApiService;
import com.harshadcodes.jobfolio.service.JobEmailDecisionService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class EmailSyncJob {

    private static final Logger log = LoggerFactory.getLogger(EmailSyncJob.class);
    private static final int MAX_RETRIES = 3;

    private final EmailConnectionRepository emailConnectionRepository;
    private final GmailApiService gmailApiService;
    private final EmailClassifier emailClassifier;
    private final EmailMatchingService emailMatchingService;
    private final ApplicationStatusService applicationStatusService;
    private final ProcessedGmailMessageRepository processedGmailMessageRepository;
    private final JobEmailDecisionService jobEmailDecisionService;

    // Off by default: the original keyword pipeline runs unless this is turned on
    @Value("${jobfolio.ai.enabled:false}")
    private boolean aiEnabled;

    @Scheduled(fixedRate = 5 * 60 * 1000)
    public void syncAllConnectedAccounts() {
        List<EmailConnection> connections = emailConnectionRepository.findBySyncEnabledTrue();

        for (EmailConnection connection : connections) {
            try {
                syncOneAccountPublic(connection);
            } catch (Exception e) {
                log.error("Email sync failed for user {}: {}", connection.getUserId(), e.getMessage());
            }
        }
    }

    public void syncOneAccountPublic(EmailConnection connection) throws Exception {
        LocalDateTime syncStartedAt = LocalDateTime.now();

        List<GmailMessageDto> messages = gmailApiService.fetchRecentMessages(
                connection, 20, connection.getLastSyncedAt());

        // Gmail returns newest-first. Process oldest-first so a status
        // progression is applied in the order it actually happened.
        Collections.reverse(messages);

        boolean aiAvailable = aiEnabled;

        for (GmailMessageDto message : messages) {
            boolean alreadyProcessed = processedGmailMessageRepository
                    .existsByEmailConnectionIdAndGmailMessageId(connection.getId(), message.getId());

            if (alreadyProcessed) {
                continue;
            }

            if (aiEnabled) {
                aiAvailable = processWithAi(connection, message, aiAvailable);
            } else {
                processWithLegacyClassifier(connection, message);
            }
        }

        if (aiEnabled && aiAvailable) {
            retryPending(connection);
        }

        connection.setLastSyncedAt(syncStartedAt);
        emailConnectionRepository.save(connection);
    }

    // Original keyword-only pipeline: runs when AI is disabled, so Gmail sync
    // never depends on Groq being available
    private void processWithLegacyClassifier(EmailConnection connection, GmailMessageDto message) {
        EmailMatchingService.MatchResult result =
                emailMatchingService.analyze(connection.getUserId(), message);

        if (result != null) {
            try {
                applicationStatusService.changeStatusForUser(
                        result.application().getId(),
                        connection.getUserId(),
                        result.newStatus(),
                        "EMAIL_SYNC"
                );
                log.info("Auto-updated application {} to {} based on email sync",
                        result.application().getId(), result.newStatus());
            } catch (Exception statusChangeError) {
                log.debug("Skipped status update for application {}: {}",
                        result.application().getId(), statusChangeError.getMessage());
            }
        }

        saveRow(connection, message.getId(), message.getSubject(), EmailProcessingStatus.COMPLETED);
    }

    /** @return whether the AI is still considered available for the rest of this run */
    private boolean processWithAi(EmailConnection connection, GmailMessageDto message, boolean aiAvailable) {
        // Level 1: cheap keyword gate decides whether Groq is worth calling at all
        if (!emailClassifier.isJobRelated(message.getSubject(), message.getSnippet())) {
            saveRow(connection, message.getId(), message.getSubject(), EmailProcessingStatus.NOT_JOB);
            return aiAvailable;
        }

        // Groq already failed earlier in this run: don't hammer it, retry next sync
        if (!aiAvailable) {
            saveRow(connection, message.getId(), message.getSubject(), EmailProcessingStatus.RETRYABLE);
            return false;
        }

        try {
            EmailContent fullContent = gmailApiService.fetchFullMessage(connection, message.getId());
            return jobEmailDecisionService.processEmail(connection, fullContent);
        } catch (Exception e) {
            // A Gmail fetch failure is not an AI outage: keep the message for retry
            log.error("Could not process message {}: {}", message.getId(), e.getMessage());
            saveRow(connection, message.getId(), message.getSubject(), EmailProcessingStatus.RETRYABLE);
            return aiAvailable;
        }
    }

    // Retries a few previously failed messages per sync (not all at once),
    // and stops at the first sign that Groq is still unavailable
    private void retryPending(EmailConnection connection) {
        List<ProcessedGmailMessage> pending = processedGmailMessageRepository
                .findTop5ByEmailConnectionIdAndProcessingStatusOrderByProcessedAtAsc(
                        connection.getId(), EmailProcessingStatus.RETRYABLE);

        for (ProcessedGmailMessage row : pending) {
            try {
                EmailContent fullContent = gmailApiService.fetchFullMessage(connection, row.getGmailMessageId());
                boolean aiWorked = jobEmailDecisionService.processEmail(connection, fullContent);
                if (!aiWorked) {
                    break;
                }
            } catch (Exception e) {
                log.error("Retry failed for message {}: {}", row.getGmailMessageId(), e.getMessage());
                int attempts = row.getRetryCount() + 1;
                row.setRetryCount(attempts);
                if (attempts >= MAX_RETRIES) {
                    row.setProcessingStatus(EmailProcessingStatus.FAILED);
                }
                processedGmailMessageRepository.save(row);
            }
        }
    }

    private void saveRow(EmailConnection connection, String gmailMessageId, String subject,
                         EmailProcessingStatus status) {
        ProcessedGmailMessage record = new ProcessedGmailMessage();
        record.setEmailConnectionId(connection.getId());
        record.setGmailMessageId(gmailMessageId);
        record.setEmailSubject(subject);
        record.setProcessingStatus(status);
        processedGmailMessageRepository.save(record);
    }
}