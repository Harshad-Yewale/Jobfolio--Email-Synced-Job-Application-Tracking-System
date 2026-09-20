package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmailClassifier {

    private static final List<String> REJECTED_KEYWORDS = List.of(
            "unfortunately", "not moving forward", "other candidates",
            "not selected", "regret to inform", "will not be proceeding", "decided not to"
    );

    private static final List<String> OFFER_KEYWORDS = List.of(
            "pleased to offer", "job offer", "offer letter", "excited to extend an offer"
    );

    private static final List<String> INTERVIEW_KEYWORDS = List.of(
            "interview", "schedule a call", "invite you to interview", "meet with the team"
    );

    private static final List<String> ASSESSMENT_KEYWORDS = List.of(
            "assessment", "coding test", "online test", "next round",
            "technical round", "hackerrank", "codility"
    );

    private static final List<String> RECEIVED_KEYWORDS = List.of(
            "received your application", "thank you for applying",
            "application received", "we have received"
    );

    // Signals that this email is a platform's confirmation of a NEW application
    // being submitted (LinkedIn, Indeed)
    private static final List<String> NEW_APPLICATION_KEYWORDS = List.of(
            "your application was sent to", "indeed application:"
    );

    // Returns null if nothing matches - not every email is status-relevant.
    // (non-AI) sync pipeline.
    public ApplicationStatus classify(String subject, String snippet) {
        String text = buildText(subject, snippet);

        if (containsAny(text, REJECTED_KEYWORDS)) return ApplicationStatus.REJECTED;
        if (containsAny(text, OFFER_KEYWORDS)) return ApplicationStatus.OFFER;
        if (containsAny(text, INTERVIEW_KEYWORDS)) return ApplicationStatus.INTERVIEW;
        if (containsAny(text, ASSESSMENT_KEYWORDS)) return ApplicationStatus.ASSESSMENT;
        if (containsAny(text, RECEIVED_KEYWORDS)) return ApplicationStatus.RECEIVED;

        return null;
    }

    // True if this looks like a LinkedIn/Indeed "application submitted" confirmation
    public boolean isNewApplicationSignal(String subject, String snippet) {
        return containsAny(buildText(subject, snippet), NEW_APPLICATION_KEYWORDS);
    }

    // Level 1 gate for the AI pipeline: is this email worth sending to Groq at all?
    // True if it matches any status keyword OR looks like a new-application confirmation.
    public boolean isJobRelated(String subject, String snippet) {
        return classify(subject, snippet) != null || isNewApplicationSignal(subject, snippet);
    }

    private String buildText(String subject, String snippet) {
        return ((subject == null ? "" : subject) + " " + (snippet == null ? "" : snippet)).toLowerCase();
    }

    private boolean containsAny(String text, List<String> keywords) {
        return keywords.stream().anyMatch(text::contains);
    }
}