package com.dukaclose.api.business;

import com.dukaclose.api.audit.AuditKind;
import com.dukaclose.api.audit.ChangeLogService;
import com.dukaclose.api.auth.LoginThrottle;
import com.dukaclose.api.auth.PasswordPolicy;
import com.dukaclose.api.auth.User;
import com.dukaclose.api.auth.UserRepository;
import com.dukaclose.api.common.ApiException;
import com.dukaclose.api.common.RecordStatus;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StaffService {

    public record ShopRef(UUID id, String name, boolean active) {}

    public record StaffMember(UUID userId, String displayName, String phone, boolean active,
                              boolean mustChangePassword, List<ShopRef> shops) {}

    private final AccessService access;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final LoginThrottle throttle;
    private final ChangeLogService changeLog;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<StaffMember> list(UUID ownerId, UUID businessId) {
        access.requireBusinessOwner(ownerId, businessId);

        Map<UUID, List<ShopRef>> shopsByUser = new HashMap<>();
        jdbc.query("""
                select m.user_id, s.id, s.name, m.status from shop_memberships m join shops s on s.id = m.shop_id
                 where s.business_id = ? order by s.name""", rs -> {
            shopsByUser.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>()).add(
                    new ShopRef(rs.getObject(2, UUID.class), rs.getString(3), "ACTIVE".equals(rs.getString(4))));
        }, businessId);

        return jdbc.query("""
                select u.id, u.display_name, u.login_identifier, u.status, u.must_change_password from users u
                 where u.id in (select m.user_id from shop_memberships m join shops s on s.id = m.shop_id
                                 where s.business_id = ?)
                   and u.id not in (select user_id from business_memberships)
                 order by lower(u.display_name)""",
                (rs, i) -> new StaffMember(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                        "ACTIVE".equals(rs.getString(4)), rs.getBoolean(5),
                        shopsByUser.getOrDefault(rs.getObject(1, UUID.class), List.of())), businessId);
    }

    /** The owner picks a new temporary password. The cashier must replace it at their next sign-in. */
    @Transactional
    public void resetPassword(UUID ownerId, UUID businessId, UUID userId, String newPassword) {
        access.requireBusinessOwner(ownerId, businessId);
        requireBusinessCashier(businessId, userId);

        User user = users.findForUpdate(userId).orElseThrow(StaffService::notFound);
        policy.check(newPassword, user.getDisplayName(), user.getLoginIdentifier());
        user.resetPassword(encoder.encode(newPassword));
        throttle.clear(user.getLoginIdentifier());          // a locked-out cashier can sign in again
        changeLog.record(businessId, null, AuditKind.CASHIER_PASSWORD_RESET, "USER", userId, ownerId, null,
                ChangeLogService.map("displayName", user.getDisplayName()));
    }

    @Transactional
    public void deactivate(UUID ownerId, UUID businessId, UUID userId) {
        access.requireBusinessOwner(ownerId, businessId);
        requireBusinessCashier(businessId, userId);

        User user = users.findForUpdate(userId).orElseThrow(StaffService::notFound);
        if (user.getStatus() == RecordStatus.ACTIVE) {
            user.deactivate();                               // also ends every session of theirs
            changeLog.record(businessId, null, AuditKind.CASHIER_DEACTIVATED, "USER", userId, ownerId,
                    ChangeLogService.map("displayName", user.getDisplayName(), "active", true),
                    ChangeLogService.map("displayName", user.getDisplayName(), "active", false));
        }
    }

    @Transactional
    public void activate(UUID ownerId, UUID businessId, UUID userId) {
        access.requireBusinessOwner(ownerId, businessId);
        requireBusinessCashier(businessId, userId);

        User user = users.findForUpdate(userId).orElseThrow(StaffService::notFound);
        if (user.getStatus() != RecordStatus.ACTIVE) {
            user.activate();
            changeLog.record(businessId, null, AuditKind.CASHIER_REACTIVATED, "USER", userId, ownerId,
                    ChangeLogService.map("displayName", user.getDisplayName(), "active", false),
                    ChangeLogService.map("displayName", user.getDisplayName(), "active", true));
        }
    }

    /** A cashier of this business and nothing else: never an owner, never someone who also works elsewhere. */
    private void requireBusinessCashier(UUID businessId, UUID userId) {
        Boolean ok = jdbc.queryForObject("""
                select exists (select 1 from shop_memberships m join shops s on s.id = m.shop_id
                                where m.user_id = ? and s.business_id = ?)
                   and not exists (select 1 from business_memberships b where b.user_id = ?)
                   and not exists (select 1 from shop_memberships m join shops s on s.id = m.shop_id
                                    where m.user_id = ? and s.business_id <> ?)""",
                Boolean.class, userId, businessId, userId, userId, businessId);
        if (!Boolean.TRUE.equals(ok)) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("CASHIER_NOT_FOUND", "No such cashier in this business");
    }
}