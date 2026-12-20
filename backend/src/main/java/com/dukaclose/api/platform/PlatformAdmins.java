package com.dukaclose.api.platform;

import com.dukaclose.api.common.ApiException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Who may run the platform. Being one gives no access to any client's shop records. */
@Component
@RequiredArgsConstructor
public class PlatformAdmins {

    private final JdbcTemplate jdbc;

    public boolean isAdmin(UUID userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from platform_admins a join users u on u.id = a.user_id
                                where a.user_id = ? and u.status = 'ACTIVE')""", Boolean.class, userId));
    }

    /** The same 403 as any other resource that is not yours. */
    public void requireAdmin(UUID userId) {
        if (!isAdmin(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "You do not have access to this resource");
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void grant(UUID userId) {
        jdbc.update("insert into platform_admins (user_id) values (?) on conflict do nothing", userId);
    }
}
