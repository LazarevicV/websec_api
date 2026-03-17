package com.example.websecurity.exception;

public class AccountLockedException extends RuntimeException {

    private final long remainingSeconds;

    public AccountLockedException(long remainingSeconds) {
        super("Account is temporarily locked due to too many failed login attempts. "
                + "Please try again in " + remainingSeconds + " seconds.");
        this.remainingSeconds = remainingSeconds;
    }

    public long getRemainingSeconds() {
        return remainingSeconds;
    }
}
