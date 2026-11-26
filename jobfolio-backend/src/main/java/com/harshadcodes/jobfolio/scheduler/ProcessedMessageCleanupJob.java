package com.harshadcodes.jobfolio.scheduler;

import com.harshadcodes.jobfolio.entity.EmailProcessingStatus;
import com.harshadcodes.jobfolio.repository.ProcessedGmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ProcessedMessageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ProcessedMessageCleanupJob.class);

    private final ProcessedGmailMessageRepository processedGmailMessageRepository;

    // Only finished rows are cleaned up. REVIEW_REQUIRED and RETRYABLE rows
    // still represent pending work, so they are never deleted here.
    @Scheduled(fixedRate = 24 * 60 * 60 * 1000)
    public void cleanupOldRecords() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(14);
        processedGmailMessageRepository.deleteByProcessedAtBeforeAndProcessingStatusIn(
                cutoff,
                List.of(EmailProcessingStatus.COMPLETED, EmailProcessingStatus.NOT_JOB, EmailProcessingStatus.FAILED)
        );
        log.info("Cleaned up finished Gmail message records older than {}", cutoff);
    }
}