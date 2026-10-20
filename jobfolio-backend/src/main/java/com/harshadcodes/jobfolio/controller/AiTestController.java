package com.harshadcodes.jobfolio.controller;

import com.harshadcodes.jobfolio.dto.response.EmailContent;
import com.harshadcodes.jobfolio.dto.response.GmailMessageDto;
import com.harshadcodes.jobfolio.dto.response.JobEmailAnalysisDto;
import com.harshadcodes.jobfolio.entity.EmailConnection;
import com.harshadcodes.jobfolio.repository.EmailConnectionRepository;
import com.harshadcodes.jobfolio.service.GmailApiService;
import com.harshadcodes.jobfolio.service.JobEmailAnalyzer;
import com.harshadcodes.jobfolio.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AiTestController {

    private final GmailApiService gmailApiService;
    private final JobEmailAnalyzer jobEmailAnalyzer;
    private final EmailConnectionRepository emailConnectionRepository;
    private final AuthUtil authUtil;

    // Fetches your 5 most recent real emails, runs each through the full
    // real body-extraction + Groq analysis pipeline, and returns the results
    @GetMapping("/api/test/ai-analyze-real")
    public List<Map<String, Object>> testWithRealEmails() throws Exception {
        Long userId = authUtil.getCurrentUserId();
        EmailConnection connection = emailConnectionRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("No Gmail connection found"));

        List<GmailMessageDto> recentMessages = gmailApiService.fetchRecentMessages(connection, 5, null);

        List<Map<String, Object>> results = new ArrayList<>();

        for (GmailMessageDto msg : recentMessages) {
            EmailContent fullEmail = gmailApiService.fetchFullMessage(connection, msg.getId());
            JobEmailAnalysisDto analysis = jobEmailAnalyzer.analyze(fullEmail);

            results.add(Map.of(
                    "subject", fullEmail.subject(),
                    "bodyPreview", fullEmail.body().length() > 200
                            ? fullEmail.body().substring(0, 200) + "..."
                            : fullEmail.body(),
                    "analysis", analysis
            ));
        }

        return results;
    }
}