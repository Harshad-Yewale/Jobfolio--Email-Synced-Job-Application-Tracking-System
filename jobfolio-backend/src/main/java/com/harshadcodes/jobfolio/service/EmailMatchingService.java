package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.response.GmailMessageDto;
import com.harshadcodes.jobfolio.entity.Application;
import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmailMatchingService {

    private final EmailClassifier emailClassifier;
    private final ApplicationRepository applicationRepository;

    private static final List<ApplicationStatus> TERMINAL_STATUSES =
            List.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED);

    // --- Original keyword-based matching - used by the non-AI fallback pipeline ---

    public MatchResult analyze(Long userId, GmailMessageDto message) {
        ApplicationStatus detectedStatus = emailClassifier.classify(message.getSubject(), message.getSnippet());

        if (detectedStatus == null) {
            return null;
        }

        List<Application> activeApplications =
                applicationRepository.findByUserIdAndStatusNotIn(userId, TERMINAL_STATUSES);

        String senderText = message.getFrom() == null ? "" : message.getFrom().toLowerCase();
        String subjectText = message.getSubject() == null ? "" : message.getSubject().toLowerCase();

        Optional<Application> matched = activeApplications.stream()
                .filter(app -> senderText.contains(app.getCompany().toLowerCase()))
                .findFirst();

        if (matched.isEmpty()) {
            matched = activeApplications.stream()
                    .filter(app -> subjectText.contains(app.getCompany().toLowerCase()))
                    .findFirst();
        }

        return matched.map(application -> new MatchResult(application, detectedStatus)).orElse(null);
    }

    public record MatchResult(Application application, ApplicationStatus newStatus) {}

    // --- AI-driven matching: match on AI-extracted company/title, with
    // explicit ambiguity detection instead of silently guessing ---

    public enum MatchOutcome { MATCHED, NO_MATCH, AMBIGUOUS }

    public record AiMatchResult(MatchOutcome outcome, Application matchedApplication, List<Application> candidates) {}

    public AiMatchResult matchByCompanyAndTitle(Long userId, String company, String jobTitle) {
        if (company == null || company.isBlank()) {
            return new AiMatchResult(MatchOutcome.NO_MATCH, null, List.of());
        }

        List<Application> activeApplications =
                applicationRepository.findByUserIdAndStatusNotIn(userId, TERMINAL_STATUSES);

        String normalizedCompany = normalize(company);

        List<Application> companyMatches = activeApplications.stream()
                .filter(app -> companyLooksLike(normalize(app.getCompany()), normalizedCompany))
                .collect(Collectors.toList());

        if (companyMatches.isEmpty()) {
            return new AiMatchResult(MatchOutcome.NO_MATCH, null, List.of());
        }

        if (companyMatches.size() == 1) {
            return new AiMatchResult(MatchOutcome.MATCHED, companyMatches.get(0), companyMatches);
        }

        // Multiple active applications at the same company - try to narrow by job title
        if (jobTitle != null && !jobTitle.isBlank()) {
            String normalizedTitle = normalize(jobTitle);

            List<Application> titleMatches = companyMatches.stream()
                    .filter(app -> companyLooksLike(normalize(app.getJobTitle()), normalizedTitle))
                    .collect(Collectors.toList());

            if (titleMatches.size() == 1) {
                return new AiMatchResult(MatchOutcome.MATCHED, titleMatches.get(0), titleMatches);
            }
        }

        // Still can't tell them apart - don't guess, this needs a human decision
        return new AiMatchResult(MatchOutcome.AMBIGUOUS, null, companyMatches);
    }

    private boolean companyLooksLike(String a, String b) {
        return a.equals(b) || a.contains(b) || b.contains(a);
    }

    private String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase().trim().replaceAll("\\s+", " ");
    }
}