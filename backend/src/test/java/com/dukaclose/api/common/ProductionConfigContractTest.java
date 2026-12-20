package com.dukaclose.api.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * The real configuration files, read the way production reads them (application-prod.yml over application.yaml,
 * secrets from the environment), must pass the production guard and keep the safe defaults.
 */
class ProductionConfigContractTest {

    private static final YamlPropertySourceLoader YAML = new YamlPropertySourceLoader();

    private static Map<String, Object> secrets() {
        Map<String, Object> secrets = new HashMap<>();
        secrets.put("DUKA_DB_URL", "jdbc:postgresql://db:5432/duka_close");
        secrets.put("DUKA_DB_USER", "duka_app");
        secrets.put("DUKA_DB_PASSWORD", "a-real-secret-of-24-chars");
        return secrets;
    }

    private static StandardEnvironment environment(Map<String, Object> secrets, boolean withProdFile) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        MutablePropertySources sources = env.getPropertySources();
        // Only what we give it: nothing from this machine's own environment
        sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        sources.addLast(new MapPropertySource("secrets", secrets));
        if (withProdFile) {
            for (PropertySource<?> source : YAML.load("prod", new ClassPathResource("application-prod.yml"))) {
                sources.addLast(source);
            }
        }
        for (PropertySource<?> source : YAML.load("base", new ClassPathResource("application.yaml"))) {
            sources.addLast(source);
        }
        env.setActiveProfiles("prod");
        return env;
    }

    @Test
    void theRealProductionConfigurationPassesTheGuard() throws IOException {
        assertThat(ProductionGuard.problems(environment(secrets(), true))).isEmpty();
    }

    @Test
    void withoutTheProductionFileTheGuardWouldStopTheStartUp() throws IOException {
        assertThat(ProductionGuard.problems(environment(secrets(), false)))
                .anySatisfy(p -> assertThat(p).contains("Secure"))
                .anySatisfy(p -> assertThat(p).contains("forward-headers-strategy"));
    }

    @Test
    void aMissingSecretStopsTheStartUpInsteadOfFallingBackToADefault() throws IOException {
        for (String missing : new String[]{"DUKA_DB_PASSWORD", "DUKA_DB_URL", "DUKA_DB_USER"}) {
            Map<String, Object> secrets = secrets();
            secrets.remove(missing);
            StandardEnvironment env = environment(secrets, true);

            assertThatThrownBy(() -> {
                env.getProperty("spring.datasource.url");
                env.getProperty("spring.datasource.username");
                env.getProperty("spring.datasource.password");
            }).as(missing).isInstanceOf(IllegalArgumentException.class).hasMessageContaining(missing);
        }
    }

    @Test
    void productionKeepsTheSafeDefaults() throws IOException {
        StandardEnvironment env = environment(secrets(), true);

        assertThat(env.getProperty("server.servlet.session.cookie.http-only")).isEqualTo("true");
        assertThat(env.getProperty("server.servlet.session.cookie.same-site")).isEqualTo("lax");
        assertThat(env.getProperty("server.error.include-stacktrace")).isEqualTo("never");
        assertThat(env.getProperty("spring.web.error.include-message")).isEqualTo("never");
        assertThat(env.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
        assertThat(env.getProperty("spring.jpa.open-in-view")).isEqualTo("false");
        assertThat(env.getProperty("spring.jpa.show-sql")).isEqualTo("false");
        assertThat(env.getProperty("server.tomcat.remoteip.remote-ip-header")).isEqualTo("x-forwarded-for");
        assertThat(env.getProperty("server.tomcat.remoteip.protocol-header")).isEqualTo("x-forwarded-proto");
    }

    @Test
    void productionNeverWaitsForeverOnTheDatabase() throws IOException {
        assertThat(environment(secrets(), true).getProperty("spring.datasource.hikari.data-source-properties.options"))
                .contains("lock_timeout=").contains("statement_timeout=").contains("idle_in_transaction_session_timeout=");
    }
}
