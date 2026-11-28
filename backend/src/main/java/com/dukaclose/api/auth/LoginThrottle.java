package com.dukaclose.api.auth;

import com.dukaclose.api.common.ThrottledException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Sliding-window lockout: at most N failures per window, per phone number and per IP.
 * Deliberately NOT transactional: a failure must be saved even when the caller then throws.
 */
@Service
@RequiredArgsConstructor
public class LoginThrottle {

    public static final int MAX_FAILURES_PER_IDENTIFIER = 5;
    public static final int MAX_FAILURES_PER_IP = 30;
    public static final Duration WINDOW = Duration.ofMinutes(15);

    private final JdbcTemplate jdbc;
    private final Clock systemClock;

    /** Throws 429 while locked. Unknown phone numbers are counted exactly like real ones. */
    public void requireNotLocked(String identifier, String ip) {
        Instant now = Instant.now(systemClock);
        long wait = Math.max(
                waitSeconds("identifier", clip(identifier, 40), MAX_FAILURES_PER_IDENTIFIER, now),
                waitSeconds("ip", clip(ip, 45), MAX_FAILURES_PER_IP, now));
        if (wait > 0) {
            throw new ThrottledException(wait);
        }
    }

    public void recordFailure(String identifier, String ip) {
        jdbc.update("insert into login_failures (identifier, ip, created_at) values (?,?,?)",
                clip(identifier, 40), clip(ip, 45), OffsetDateTime.ofInstant(Instant.now(systemClock), ZoneOffset.UTC));
    }

    public void clear(String identifier) {
        jdbc.update("delete from login_failures where identifier = ?", clip(identifier, 40));
    }

    /** Seconds until the oldest of the latest `limit` failures leaves the window, or 0 when not locked. */
    private long waitSeconds(String column, String value, int limit, Instant now) {
        OffsetDateTime windowStart = OffsetDateTime.ofInstant(now.minus(WINDOW), ZoneOffset.UTC);
        List<Instant> recent = jdbc.query(
                "select created_at from login_failures where " + column + " = ? and created_at > ? "
                        + "order by created_at desc limit ?",
                (rs, i) -> rs.getObject(1, OffsetDateTime.class).toInstant(), value, windowStart, limit);
        if (recent.size() < limit) {
            return 0;
        }
        long millis = Duration.between(now, recent.get(limit - 1).plus(WINDOW)).toMillis();
        return Math.max(1, (millis + 999) / 1000);
    }

    private static String clip(String text, int max) {
        String value = text == null ? "" : text;
        return value.length() <= max ? value : value.substring(0, max);
    }

    @Scheduled(fixedDelay = 3_600_000)
    void purge() {
        jdbc.update("delete from login_failures where created_at < ?",
                OffsetDateTime.ofInstant(Instant.now(systemClock).minus(Duration.ofDays(2)), ZoneOffset.UTC));
    }
}