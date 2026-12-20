package com.dukaclose.api.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

/** Each unsafe production setting on its own, then the guard as a whole. */
class ProductionGuardTest {

    /** Everything a correct production start-up has. */
    private static MockEnvironment safe() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("spring.datasource.password", "a-real-secret-of-24-chars");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://db:5432/duka_close");
        env.setProperty("server.servlet.session.cookie.secure", "true");
        env.setProperty("server.forward-headers-strategy", "native");
        env.setProperty("management.endpoints.web.exposure.include", "health");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");
        return env;
    }

    private static List<String> problemsWith(String key, String value) {
        MockEnvironment env = safe();
        env.setProperty(key, value);
        return ProductionGuard.problems(env);
    }

    @Test
    void aSafeConfigurationPasses() {
        assertThat(ProductionGuard.problems(safe())).isEmpty();
        assertThatCode(() -> new ProductionGuard(safe())).doesNotThrowAnyException();
    }

    @Test
    void theDevProfileNextToProdIsRefused() {
        MockEnvironment env = safe();
        env.setActiveProfiles("prod", "dev");
        assertThat(ProductionGuard.problems(env)).singleElement().asString().contains("dev profile");
    }

    @Test
    void aShortOrDevelopmentDatabasePasswordIsRefused() {
        assertThat(problemsWith("spring.datasource.password", "short-secret")).singleElement().asString()
                .contains("DUKA_DB_PASSWORD");
        assertThat(problemsWith("spring.datasource.password", "duka_dev_password")).singleElement().asString()
                .contains("DUKA_DB_PASSWORD");
    }

    @Test
    void theDevelopmentDatabaseIsRefused() {
        assertThat(problemsWith("spring.datasource.url", "jdbc:postgresql://localhost:5433/duka_close"))
                .singleElement().asString().contains("development database");
    }

    @Test
    void insecureSessionCookiesAreRefused() {
        assertThat(problemsWith("server.servlet.session.cookie.secure", "false")).singleElement().asString()
                .contains("Secure");
    }

    @Test
    void ignoringForwardedHeadersIsRefusedBecauseTheLockoutWouldSeeOnlyTheProxy() {
        assertThat(problemsWith("server.forward-headers-strategy", "none")).singleElement().asString()
                .contains("forward-headers-strategy");
        assertThat(problemsWith("server.forward-headers-strategy", "framework")).hasSize(1);
    }

    @Test
    void exposingAnyActuatorEndpointButHealthIsRefused() {
        assertThat(problemsWith("management.endpoints.web.exposure.include", "health,env")).hasSize(1);
        assertThat(problemsWith("management.endpoints.web.exposure.include", "*")).singleElement().asString()
                .contains("health");
    }

    @Test
    void lettingHibernateChangeTheSchemaIsRefused() {
        assertThat(problemsWith("spring.jpa.hibernate.ddl-auto", "update")).singleElement().asString()
                .contains("Flyway");
    }

    @Test
    void aDevelopmentDateOffsetIsRefused() {
        assertThat(problemsWith("duka.dev.date-offset-days", "3")).singleElement().asString().contains("date offset");
        assertThat(problemsWith("duka.dev.date-offset-days", "0")).isEmpty();
    }

    @Test
    void everyProblemIsReportedAtOnce() {
        MockEnvironment empty = new MockEnvironment();
        empty.setActiveProfiles("prod");
        assertThat(ProductionGuard.problems(empty)).hasSize(5);         // password, cookie, proxy, actuator, schema
    }

    @Test
    void theGuardStopsTheStartUpAndSaysWhy() {
        MockEnvironment env = safe();
        env.setProperty("server.servlet.session.cookie.secure", "false");

        assertThatThrownBy(() -> new ProductionGuard(env)).isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Refusing to start in production")
                .hasMessageContaining("Secure");
    }

    @Test
    void theGuardOnlyRunsInProduction() {
        ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(ProductionGuard.class);

        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(ProductionGuard.class));
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("prod"))
                .run(context -> assertThat(context).hasFailed());
    }
}
