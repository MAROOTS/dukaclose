package com.dukaclose.api.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Outermost filter: gives every request an id and writes one access line when it finishes.
 * The access line never contains a query string, a body, a header or a cookie, because customer searches carry
 * names and phone numbers and sign-ins carry passwords.
 */
@Component("dukaRequestContextFilter")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestContextFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String REQUEST_ID = "requestId";
    public static final String USER_ID = "userId";

    // Only safe characters are accepted from a caller, so an id can never forge or break a log line
    private static final Pattern VALID_ID = Pattern.compile("^[A-Za-z0-9._-]{8,64}$");
    private static final Logger ACCESS = LoggerFactory.getLogger("com.dukaclose.api.access");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String id = incoming != null && VALID_ID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
        MDC.put(REQUEST_ID, id);
        response.setHeader(HEADER, id);

        long started = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long millis = (System.nanoTime() - started) / 1_000_000;
            String path = clean(request.getRequestURI());
            if (path.startsWith("/actuator/health")) {
                ACCESS.debug("{} {} -> {} in {}ms", clean(request.getMethod()), path, response.getStatus(), millis);
            } else {
                ACCESS.info("{} {} -> {} in {}ms ip={}", clean(request.getMethod()), path, response.getStatus(),
                        millis, clean(request.getRemoteAddr()));
            }
            MDC.remove(REQUEST_ID);
            MDC.remove(USER_ID);
        }
    }

    private static String clean(String text) {
        if (text == null) return "";
        String safe = text.replaceAll("[\\r\\n\\t]", "_");
        return safe.length() <= 200 ? safe : safe.substring(0, 200);
    }
}
