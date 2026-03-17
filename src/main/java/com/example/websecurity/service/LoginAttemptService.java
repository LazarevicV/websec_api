package com.example.websecurity.service;

import com.example.websecurity.exception.AccountLockedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

@Service
@Slf4j
public class LoginAttemptService {

    @Value("${websec.login.max-attempts:5}")
    private int maxAttempts;

    @Value("${websec.login.lockout-duration-minutes:15}")
    private long lockoutDurationMinutes;

    private final Map<String, LoginAttemptData> attemptsCache = new ConcurrentHashMap<>();

    /**
     * Called when login succeeds — resets the failed attempt counter for this email.
     */
    public void loginSucceeded(String email) {
        attemptsCache.remove(email.toLowerCase());
        log.info("Login Attempt Service: Cleared failed attempts for {}", email);
    }

    /**
     * Called when login fails — increments the counter and locks the account
     * once the maximum number of attempts is reached.
     */
    public void loginFailed(String email) {
        String key = email.toLowerCase();
        LoginAttemptData existing = attemptsCache.getOrDefault(key, new LoginAttemptData(0, null));

        // If an old lockout has already expired, reset the counter
        if (existing.lockedUntil != null && LocalDateTime.now().isAfter(existing.lockedUntil)) {
            existing = new LoginAttemptData(0, null);
        }

        int newCount = existing.failedAttempts + 1;
        LocalDateTime lockUntil = existing.lockedUntil;

        if (newCount >= maxAttempts) {
            lockUntil = LocalDateTime.now().plusMinutes(lockoutDurationMinutes);
            log.warn("Login Attempt Service: Account {} locked until {} after {} failed attempts",
                    email, lockUntil, newCount);
        } else {
            log.info("Login Attempt Service: Failed attempt {} of {} for {}", newCount, maxAttempts, email);
        }

        attemptsCache.put(key, new LoginAttemptData(newCount, lockUntil));
    }

    /**
     * Checks if the given email is currently locked out.
     * If the lockout period has expired, the record is automatically cleared.
     *
     * @throws AccountLockedException if the account is still locked
     */
    public void checkNotBlocked(String email) {
        String key = email.toLowerCase();
        LoginAttemptData data = attemptsCache.get(key);

        if (data == null || data.lockedUntil == null) {
            return;
        }

        long remaining = ChronoUnit.SECONDS.between(LocalDateTime.now(), data.lockedUntil);

        if (remaining <= 0) {
            // Lockout expired — clean up and allow login
            attemptsCache.remove(key);
            log.info("Login Attempt Service: Lockout expired for {}, allowing login", email);
            return;
        }

        log.info("Login Attempt Service: Login blocked for {} — {} seconds remaining", email, remaining);
        throw new AccountLockedException(remaining);
    }

    private record LoginAttemptData(int failedAttempts, LocalDateTime lockedUntil) {
    }
}
