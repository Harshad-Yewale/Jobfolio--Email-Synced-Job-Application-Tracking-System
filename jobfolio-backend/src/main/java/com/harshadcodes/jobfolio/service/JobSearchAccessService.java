package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.entity.User;
import com.harshadcodes.jobfolio.exception.JobSearchAccessException;
import com.harshadcodes.jobfolio.repository.UserRepository;
import com.harshadcodes.jobfolio.util.AuthUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class JobSearchAccessService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchAccessService.class);

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final Duration LOCKOUT = Duration.ofHours(24);

    private final AuthUtil authUtil;
    private final UserRepository userRepository;
    private final boolean gateEnabled;
    private final String accessCode; // null when no code is configured

    public JobSearchAccessService(AuthUtil authUtil,
                                  UserRepository userRepository,
                                  @Value("${jobfolio.jobsearch.gate.enabled:true}") boolean gateEnabled,
                                  @Value("${jobfolio.jobsearch.gate.access-code:}") String accessCode) {
        this.authUtil = authUtil;
        this.userRepository = userRepository;
        this.gateEnabled = gateEnabled;

        String trimmed = accessCode == null ? "" : accessCode.trim();
        this.accessCode = trimmed.isEmpty() ? null : trimmed;

        if (gateEnabled && this.accessCode == null) {
            log.warn("Job search gate is ON but no access code is configured: nobody can unlock it");
        }
    }

    public boolean isGateEnabled() {
        return gateEnabled;
    }

    public boolean isUnlocked() {
        return !gateEnabled || authUtil.getCurrentUser().isJobSearchUnlocked();
    }

    public void requireUnlocked() {
        if (!isUnlocked()) {
            throw new JobSearchAccessException(HttpStatus.FORBIDDEN,
                    "Job search is locked. Enter the access code to unlock it.");
        }
    }

    // Deliberately NOT @Transactional: the failed-attempt count has to be saved
    // even though this method then throws. A transaction around it would roll
    // the count back together with the exception.
    public void unlock(String submittedCode) {
        if (!gateEnabled) {
            return;
        }

        if (accessCode == null) {
            throw new JobSearchAccessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Job search unlock is not configured on this server");
        }

        User user = authUtil.getCurrentUser();
        if (user.isJobSearchUnlocked()) {
            return;
        }

        Long userId = user.getId();

        userRepository.clearExpiredLock(userId, LocalDateTime.now());

        // Takes an attempt BEFORE the code is checked. The update only succeeds
        // while attempts remain, so parallel requests can't all get a guess in
        // before the counter catches up.
        if (userRepository.reserveUnlockAttempt(userId, MAX_FAILED_ATTEMPTS) == 0) {
            throw new JobSearchAccessException(HttpStatus.TOO_MANY_REQUESTS, lockedMessage(userId));
        }

        if (accessCode.equals(submittedCode.trim())) {
            userRepository.markJobSearchUnlocked(userId);
            log.info("Job search unlocked for user {}", userId);
            return;
        }

        // Wrong code. The lock only starts once all attempts are used.
        userRepository.lockUnlockAttempts(userId, MAX_FAILED_ATTEMPTS, LocalDateTime.now().plus(LOCKOUT));

        int used = userRepository.findById(userId).map(User::getJobSearchFailedAttempts).orElse(MAX_FAILED_ATTEMPTS);
        int remaining = MAX_FAILED_ATTEMPTS - used;

        String message = remaining > 0
                ? "Incorrect access code. " + remaining + (remaining == 1 ? " attempt left." : " attempts left.")
                : "Incorrect access code. No attempts left, try again in 24 hours.";

        throw new JobSearchAccessException(HttpStatus.FORBIDDEN, message);
    }

    private String lockedMessage(Long userId) {
        LocalDateTime until = userRepository.findById(userId)
                .map(User::getJobSearchLockedUntil)
                .orElse(null);

        if (until == null) {
            return "Too many incorrect attempts. Try again in 24 hours.";
        }

        long minutes = Math.max(1, Duration.between(LocalDateTime.now(), until).toMinutes());
        long hours = (minutes + 59) / 60;
        return "Too many incorrect attempts. Try again in about " + hours + (hours == 1 ? " hour." : " hours.");
    }
}