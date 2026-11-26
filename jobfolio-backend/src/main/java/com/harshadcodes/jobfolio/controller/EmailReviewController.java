package com.harshadcodes.jobfolio.controller;

import com.harshadcodes.jobfolio.dto.request.ResolveReviewRequest;
import com.harshadcodes.jobfolio.dto.response.ReviewItemResponse;
import com.harshadcodes.jobfolio.service.EmailReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/email-ai/review")
@RequiredArgsConstructor
public class EmailReviewController {

    private final EmailReviewService emailReviewService;

    @GetMapping
    public ResponseEntity<List<ReviewItemResponse>> getPending() {
        return ResponseEntity.ok(emailReviewService.getPendingItems());
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> getCount() {
        return ResponseEntity.ok(Map.of("count", emailReviewService.getPendingCount()));
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable Long id, @Valid @RequestBody ResolveReviewRequest request) {
        emailReviewService.resolve(id, request);
        return ResponseEntity.noContent().build();
    }
}