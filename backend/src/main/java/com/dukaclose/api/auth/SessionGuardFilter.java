package com.dukaclose.api.auth;

import com.dukaclose.api.common.RequestContextFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs inside the security chain only (it is NOT a Spring bean, so it is not registered a second time).
 * A session lives only while the user is ACTIVE and its session_version still matches. A person who must
 * choose a new password can do nothing else first.
 */
public final class SessionGuardFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_WHILE_PASSWORD_MUST_CHANGE =
            Set.of("/api/v1/me", "/api/v1/auth/logout", "/api/v1/auth/change-password");

    private record Row(String status, int sessionVersion, boolean mustChange) {}

    private final JdbcTemplate jdbc;

    public SessionGuardFilter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails principal) {
            List<Row> rows = jdbc.query(
                    "select status, session_version, must_change_password from users where id = ?",
                    (rs, i) -> new Row(rs.getString(1), rs.getInt(2), rs.getBoolean(3)), principal.userId());
            boolean valid = !rows.isEmpty() && "ACTIVE".equals(rows.get(0).status())
                    && rows.get(0).sessionVersion() == principal.sessionVersion();

            if (!valid) {
                // The session is dead. Carry on anonymously: a protected endpoint answers 401, and a
                // fresh login from a browser holding a stale cookie still works.
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
            } else {
                MDC.put(RequestContextFilter.USER_ID, principal.userId().toString());
                if (rows.get(0).mustChange()
                        && !ALLOWED_WHILE_PASSWORD_MUST_CHANGE.contains(request.getRequestURI())) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write("{\"code\":\"PASSWORD_CHANGE_REQUIRED\","
                            + "\"message\":\"Choose your own password before you continue.\"}");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}