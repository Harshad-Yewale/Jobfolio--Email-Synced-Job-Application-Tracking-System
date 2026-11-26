package com.harshadcodes.jobfolio.repository;

import com.harshadcodes.jobfolio.entity.EmailProcessingStatus;
import com.harshadcodes.jobfolio.entity.ProcessedGmailMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProcessedGmailMessageRepository extends JpaRepository<ProcessedGmailMessage, Long> {

    boolean existsByEmailConnectionIdAndGmailMessageId(Long emailConnectionId, String gmailMessageId);

    Optional<ProcessedGmailMessage> findByEmailConnectionIdAndGmailMessageId(Long emailConnectionId, String gmailMessageId);

    Optional<ProcessedGmailMessage> findByIdAndEmailConnectionId(Long id, Long emailConnectionId);

    List<ProcessedGmailMessage> findByEmailConnectionIdAndProcessingStatusOrderByProcessedAtDesc(
            Long emailConnectionId, EmailProcessingStatus status);

    List<ProcessedGmailMessage> findTop5ByEmailConnectionIdAndProcessingStatusOrderByProcessedAtAsc(
            Long emailConnectionId, EmailProcessingStatus status);

    long countByEmailConnectionIdAndProcessingStatus(Long emailConnectionId, EmailProcessingStatus status);

    @Transactional
    void deleteByProcessedAtBeforeAndProcessingStatusIn(LocalDateTime cutoff, Collection<EmailProcessingStatus> statuses);
}