package com.dukaclose.api.platform;

import com.dukaclose.api.auth.AppUserDetails;
import com.dukaclose.api.common.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs inside the security chain only, right after the session guard (NOT a Spring bean, so it is not registered
 * twice). Every request about one client's data names that client in its path: /shops/{shopId}/... or
 * /businesses/{businessId}/... . The client's subscription, worked out from its dates on this very request, decides
 * whether the request may go ahead. Everything else (sign-in, /me, the shop list, the platform console) is not about
 * one client's data and passes. Creating a shop names its business in the body, so ShopService checks that itself.
 */
public final class SubscriptionFilter extends OncePerRequestFilter {

    private static final String UUID_PATTERN = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
    private static final Pattern CLIENT_SCOPED = Pattern.compile("^/api/v1/(shops|businesses)/(" + UUID_PATTERN + ")(/.*)?$");
    /** A client must always be able to see why they are limited. */
    private static final Pattern ALWAYS_ALLOWED = Pattern.compile("^/api/v1/businesses/" + UUID_PATTERN + "/subscription$");

    private final SubscriptionService subscriptions;

    public SubscriptionFilter(SubscriptionService subscriptions) {
        this.subscriptions = subscriptions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI();
        Matcher scoped = CLIENT_SCOPED.matcher(path);

        if (auth != null && auth.getPrincipal() instanceof AppUserDetails && scoped.matches()
                && !ALWAYS_ALLOWED.matcher(path).matches()) {
            UUID id = UUID.fromString(scoped.group(2));
            SubscriptionState state = "shops".equals(scoped.group(1))
                    ? subscriptions.stateForShop(id) : subscriptions.stateForBusiness(id);
            // null: no such shop or business. There is no client data to protect, and the endpoint's own access
            // check gives the same 403 as for someone else's shop.
            if (state != null && !SubscriptionPolicy.permits(state.access(), request.getMethod(), path)) {
                refuse(response, SubscriptionRefusal.of(state));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static void refuse(HttpServletResponse response, ApiError error) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // the codes and messages are our own constants, with no quotes or backslashes in them
        response.getWriter().write("{\"code\":\"" + error.code() + "\",\"message\":\"" + error.message() + "\"}");
    }
}
