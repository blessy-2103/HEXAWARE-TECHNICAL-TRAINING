package com.hexaware.day17.set3;

import java.time.Instant;

public record Learner(
        Long learnerId,
        String fullName,
        String courseCode,
        int completionPct,
        Instant updatedAt
) {}

public record LearnerProgress(
        long learnerId,
        String fullName,
        String courseCode,
        int completionPct,
        Instant updatedAt
) {}

public record ProgressUpdateItem(
        long learnerId,
        int newCompletionPct
) {}

public class LearnerDataAccessException extends RuntimeException {
    private final boolean transientFailure;

    public LearnerDataAccessException(String message, boolean transientFailure, Throwable cause) {
        super(message, cause);
        this.transientFailure = transientFailure;
    }

    public boolean isTransientFailure() {
        return transientFailure;
    }
}
