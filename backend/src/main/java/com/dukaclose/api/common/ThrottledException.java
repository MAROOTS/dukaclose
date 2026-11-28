package com.dukaclose.api.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ThrottledException extends ApiException {

    private final long retryAfterSeconds;

    public ThrottledException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS", message(retryAfterSeconds));
        this.retryAfterSeconds = retryAfterSeconds;
    }

    private static String message(long seconds) {
        long minutes = Math.max(1, (seconds + 59) / 60);
        return "Too many attempts. Try again in " + minutes + (minutes == 1 ? " minute." : " minutes.");
    }
}