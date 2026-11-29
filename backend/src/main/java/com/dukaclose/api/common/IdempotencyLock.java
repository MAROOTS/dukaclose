package com.dukaclose.api.common;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class IdempotencyLock {

    private final JdbcTemplate jdbc;

    /**
     * Makes requests that carry the same key take turns. The second one waits here until the first has committed,
     * and then finds its record when it looks for a replay. Released automatically at commit or rollback.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire(UUID shopId, UUID key) {
        jdbc.queryForObject("select count(*) from (select pg_advisory_xact_lock(hashtextextended(?, 0))) t",
                Long.class, shopId + ":" + key);
    }
}