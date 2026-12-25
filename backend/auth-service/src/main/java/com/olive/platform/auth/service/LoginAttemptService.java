package com.olive.platform.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory brute-force protection for authentication login attempts (OWASP API2).
 */
@Service
public class LoginAttemptService {

    private final int maxFailedAttempts;
    private final long lockDurationSeconds;
    private final ConcurrentHashMap<String, AttemptState> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(
            @Value("${app.security.login.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${app.security.login.lock-duration-seconds:900}") long lockDurationSeconds
    ) {
        this.maxFailedAttempts = Math.max(1, maxFailedAttempts);
        this.lockDurationSeconds = Math.max(1L, lockDurationSeconds);
    }

    public boolean isBlocked(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        AttemptState state = attempts.get(normalize(key));
        if (state == null || state.lockedUntil == null) {
            return false;
        }
        if (Instant.now().isAfter(state.lockedUntil)) {
            attempts.remove(normalize(key));
            return false;
        }
        return true;
    }

    public void recordFailure(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        String normalized = normalize(key);
        attempts.compute(normalized, (k, existing) -> {
            int nextCount = (existing == null ? 0 : existing.failures) + 1;
            Instant lockUntil = nextCount >= maxFailedAttempts
                    ? Instant.now().plusSeconds(lockDurationSeconds)
                    : null;
            return new AttemptState(nextCount, lockUntil);
        });
    }

    public void recordSuccess(String key) {
        if (key != null && !key.isBlank()) {
            attempts.remove(normalize(key));
        }
    }

    public void resetAll() {
        attempts.clear();
    }

    private String normalize(String key) {
        return key.trim().toLowerCase();
    }

    private record AttemptState(int failures, Instant lockedUntil) {
    }
}
