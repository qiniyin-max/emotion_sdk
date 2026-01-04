package com.affect.sdk.core;

public class RetryPolicy {
    private final int maxAttempts;
    private final long baseDelayMs;

    public RetryPolicy(int maxAttempts, long baseDelayMs) {
        this.maxAttempts = maxAttempts;
        this.baseDelayMs = baseDelayMs;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public long getBaseDelayMs() {
        return baseDelayMs;
    }

    public long getDelayMs(int attempt) {
        return baseDelayMs * (long) Math.pow(2, attempt - 1);
    }
}