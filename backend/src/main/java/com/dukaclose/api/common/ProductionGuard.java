package com.dukaclose.api.common;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/** Refuses to start in production with any setting that would be unsafe. Better a loud stop than a quiet risk. */
@Component
@Profile("prod")
public class ProductionGuard {

    private static final Logger log = LoggerFactory.getLogger(ProductionGuard.class);

    public ProductionGuard(Environment env) {
        List<String> problems = problems(env);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start in production:\n - " + String.join("\n - ", problems));
        }
        log.info("Production configuration checks passed");
    }

    public static List<String> problems(Environment env) {
        List<String> problems = new ArrayList<>();

        if (env.acceptsProfiles(Profiles.of("dev"))) {
            problems.add("The dev profile is active. It seeds known passwords and must never run together with prod.");
        }
        String password = env.getProperty("spring.datasource.password", "");
        if (password.length() < 16 || password.equals("duka_dev_password")) {
            problems.add("The database password must be a real secret of at least 16 characters (DUKA_DB_PASSWORD).");
        }
        String url = env.getProperty("spring.datasource.url", "");
        if (url.contains("localhost:5433/duka_close") && !url.contains("duka_close_")) {
            problems.add("The database URL still points at the development database.");
        }
        if (!env.getProperty("server.servlet.session.cookie.secure", Boolean.class, false)) {
            problems.add("Session cookies must be Secure (server.servlet.session.cookie.secure=true).");
        }
        if (!"native".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy", ""))) {
            problems.add("Forwarded headers must be handled (server.forward-headers-strategy=native), "
                    + "or the login lockout would see only the proxy's address.");
        }
        if (!"health".equals(env.getProperty("management.endpoints.web.exposure.include", ""))) {
            problems.add("Only the health endpoint may be exposed (management.endpoints.web.exposure.include=health).");
        }
        if (!"validate".equals(env.getProperty("spring.jpa.hibernate.ddl-auto", ""))) {
            problems.add("The database schema may only be changed by Flyway (spring.jpa.hibernate.ddl-auto=validate).");
        }
        if (env.getProperty("duka.dev.date-offset-days", Integer.class, 0) != 0) {
            problems.add("The development date offset must not be set in production.");
        }
        return problems;
    }
}