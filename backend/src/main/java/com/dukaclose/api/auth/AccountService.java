package com.dukaclose.api.auth;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.common.ApiException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final LoginThrottle throttle;
    private final ChangeLogService changeLog;
    private final AppUserDetailsService principals;
    private final JdbcTemplate jdbc;

    /**
     * noRollbackFor: a wrong current password must still be counted, and nothing is written before that point.
     * Returns the signed-in person as they are now, so the caller can keep THIS session alive while every
     * other session of theirs dies (the session version moved on).
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AppUserDetails changePassword(UUID userId, String ip, String current, String next) {
        String key = "chg:" + userId;                       // 40 characters: fits the throttle's column
        throttle.requireNotLocked(key, ip);

        User user = users.findForUpdate(userId)
                .orElseThrow(() -> ApiException.forbidden("FORBIDDEN", "You do not have access to this resource"));
        if (!encoder.matches(current, user.getPasswordHash())) {
            throttle.recordFailure(key, ip);
            throw ApiException.badRequest("WRONG_PASSWORD", "Your current password is not right.");
        }
        if (encoder.matches(next, user.getPasswordHash())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Choose a password you have not just used.");
        }
        policy.check(next, user.getDisplayName(), user.getLoginIdentifier());

        user.changePassword(encoder.encode(next));
        // The session guard checks this version through JDBC on the next request.
        users.flush();
        for (UUID businessId : businessIdsOf(userId)) {
            changeLog.record(businessId, null, AuditKind.PASSWORD_CHANGED, "USER", userId, userId, null,
                    ChangeLogService.map("displayName", user.getDisplayName()));
        }
        throttle.clear(key);
        return principals.toPrincipal(user);
    }

    private List<UUID> businessIdsOf(UUID userId) {
        return jdbc.query("""
                select business_id from business_memberships where user_id = ? and status = 'ACTIVE'
                union
                select s.business_id from shop_memberships m join shops s on s.id = m.shop_id
                 where m.user_id = ? and m.status = 'ACTIVE'""",
                (rs, i) -> rs.getObject(1, UUID.class), userId, userId);
    }
}
