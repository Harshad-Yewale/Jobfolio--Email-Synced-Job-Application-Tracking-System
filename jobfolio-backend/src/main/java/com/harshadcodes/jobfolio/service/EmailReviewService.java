package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.request.ResolveReviewRequest;
import com.harshadcodes.jobfolio.dto.response.ReviewItemResponse;
import com.harshadcodes.jobfolio.entity.*;
import com.harshadcodes.jobfolio.exception.InvalidReviewRequestException;
import com.harshadcodes.jobfolio.exception.InvalidStatusTransitionException;
import com.harshadcodes.jobfolio.repository.ApplicationRepository;
import com.harshadcodes.jobfolio.repository.EmailConnectionRepository;
import com.harshadcodes.jobfolio.repository.ProcessedGmailMessageRepository;
import com.harshadcodes.jobfolio.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class EmailReviewService {

    private final EmailConnectionRepository emailConnectionRepository;
    private final ProcessedGmailMessageRepository processedGmailMessageRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationService applicationService;
    private final ApplicationStatusService applicationStatusService;
    private final AuthUtil authUtil;

    public List<ReviewItemResponse> getPendingItems() {
        Optional<EmailConnection> connection = emailConnectionRepository.findByUserId(authUtil.getCurrentUserId());
        if (connection.isEmpty()) return List.of();

        return processedGmailMessageRepository
                .findByEmailConnectionIdAndProcessingStatusOrderByProcessedAtDesc(
                        connection.get().getId(), EmailProcessingStatus.REVIEW_REQUIRED)
                .stream()
                .map(ReviewItemResponse::from)
                .toList();
    }

    public long getPendingCount() {
        return emailConnectionRepository.findByUserId(authUtil.getCurrentUserId())
                .map(c -> processedGmailMessageRepository.countByEmailConnectionIdAndProcessingStatus(
                        c.getId(), EmailProcessingStatus.REVIEW_REQUIRED))
                .orElse(0L);
    }

    @Transactional
    public void resolve(Long itemId, ResolveReviewRequest request) {
        Long userId = authUtil.getCurrentUserId();

        EmailConnection connection = emailConnectionRepository.findByUserId(userId)
                .orElseThrow(() -> new InvalidReviewRequestException("No Gmail connection found"));

        ProcessedGmailMessage item = processedGmailMessageRepository
                .findByIdAndEmailConnectionId(itemId, connection.getId())
                .orElseThrow(() -> new InvalidReviewRequestException("Review item not found"));

        if (item.getProcessingStatus() != EmailProcessingStatus.REVIEW_REQUIRED) {
            throw new InvalidReviewRequestException("This item has already been resolved");
        }

        switch (request.getDecision()) {
            case LINK_EXISTING -> linkExisting(userId, item, request);
            case CREATE_APPLICATION -> createApplication(userId, item, request);
            case IGNORE -> { /* nothing to apply, just mark resolved below */ }
        }

        item.setProcessingStatus(EmailProcessingStatus.COMPLETED);
        item.setResolvedAt(LocalDateTime.now());
        processedGmailMessageRepository.save(item);
    }

    private void linkExisting(Long userId, ProcessedGmailMessage item, ResolveReviewRequest request) {
        if (request.getApplicationId() == null) {
            throw new InvalidReviewRequestException("Choose an application to link");
        }

        // Ownership check: only the user's own applications can be linked
        Application application = applicationRepository.findByIdAndUserId(request.getApplicationId(), userId)
                .orElseThrow(() -> new InvalidReviewRequestException("Application not found"));

        ApplicationStatus status = request.getStatus();
        if (status == null && "STATUS_UPDATE".equals(item.getDetectedEventType())) {
            status = parseStatus(item.getDetectedStatus());
        }

        if (status != null) {
            applyStatus(application.getId(), userId, status);
        }

        item.setLinkedApplicationId(application.getId());
    }

    private void createApplication(Long userId, ProcessedGmailMessage item, ResolveReviewRequest request) {
        String company = firstNonBlank(request.getCompany(), item.getDetectedCompany());
        String jobTitle = firstNonBlank(request.getJobTitle(), item.getDetectedJobTitle());

        if (company == null || jobTitle == null) {
            throw new InvalidReviewRequestException("Company and job title are required");
        }

        // DuplicateApplicationException (409) propagates to the user if it already exists
        Application created = applicationService.createApplicationForUser(
                userId, jobTitle, company, null, request.getLocation(),
                firstNonBlank(request.getSource(), "Email"), "EMAIL_SYNC");

        if (request.getStatus() != null && request.getStatus() != ApplicationStatus.APPLIED) {
            applyStatus(created.getId(), userId, request.getStatus());
        }

        item.setLinkedApplicationId(created.getId());
    }

    private void applyStatus(Long applicationId, Long userId, ApplicationStatus status) {
        try {
            applicationStatusService.changeStatusForUser(applicationId, userId, status, "EMAIL_SYNC");
        } catch (InvalidStatusTransitionException alreadyThere) {
            // already at that status, or terminal - linking is still valid
        }
    }

    private ApplicationStatus parseStatus(String value) {
        if (value == null) return null;
        try {
            return ApplicationStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return null;
    }
}