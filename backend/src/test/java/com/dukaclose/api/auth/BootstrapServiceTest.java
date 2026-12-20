package com.dukaclose.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dukaclose.api.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** The very first owner on an empty system. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BootstrapServiceTest {

    static final String PASSWORD = "kahawa-tamu-9";

    @Autowired BootstrapService bootstrap;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void anEmptySystem() {
        // TRUNCATE is transactional in PostgreSQL: the test's rollback brings everything back
        jdbc.execute("truncate users, businesses cascade");
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void theFirstOwnerIsCreatedWithTheirBusiness() {
        assertThat(bootstrap.createFirstOwner(" Duka Yetu ", " Amina ", "0712 000 111", PASSWORD)).isTrue();

        User owner = users.findByLoginIdentifier("+254712000111").orElseThrow();
        assertThat(owner.getDisplayName()).isEqualTo("Amina");
        assertThat(encoder.matches(PASSWORD, owner.getPasswordHash())).isTrue();
        assertThat(jdbc.queryForObject("select name from businesses", String.class)).isEqualTo("Duka Yetu");
        assertThat(jdbc.queryForObject("select role from business_memberships where user_id = ? and status = 'ACTIVE'",
                String.class, owner.getId())).isEqualTo("OWNER");
    }

    @Test
    void theSetupPasswordOnlyWorksToChooseARealOne() {
        bootstrap.createFirstOwner("Duka Yetu", "Amina", "0712000111", PASSWORD);

        assertThat(users.findByLoginIdentifier("+254712000111").orElseThrow().isMustChangePassword()).isTrue();
    }

    @Test
    void theFirstOwnerRunsThePlatformAndTheirBusinessIsNeverBilled() {
        bootstrap.createFirstOwner("Duka Yetu", "Amina", "0712000111", PASSWORD);

        User owner = users.findByLoginIdentifier("+254712000111").orElseThrow();
        assertThat(jdbc.queryForList("select user_id from platform_admins", java.util.UUID.class))
                .containsExactly(owner.getId());
        assertThat(jdbc.queryForObject("select p.code || ' ' || s.billing_exempt || ' ' || coalesce(s.state_override, '-') "
                + "|| ' ' || coalesce(s.trial_ends_on::text, '-') from business_subscriptions s join plans p on p.id = s.plan_id",
                String.class)).isEqualTo("BUSINESS true - -");
    }

    @Test
    void itDoesNothingOnceAnyoneExists() {
        bootstrap.createFirstOwner("Duka Yetu", "Amina", "0712000111", PASSWORD);

        assertThat(bootstrap.createFirstOwner("Second Try", "Mallory", "0712000222", PASSWORD)).isFalse();
        assertThat(count("users")).isEqualTo(1);
        assertThat(count("businesses")).isEqualTo(1);
    }

    @Test
    void aWeakSetupPasswordStopsItAndLeavesNothingBehind() {
        assertThatThrownBy(() -> bootstrap.createFirstOwner("Duka Yetu", "Amina", "0712000111", "password123"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("WEAK_PASSWORD"));
        assertThat(count("users")).isZero();
        assertThat(count("businesses")).isZero();
    }

    @Test
    void anInvalidPhoneStopsIt() {
        assertThatThrownBy(() -> bootstrap.createFirstOwner("Duka Yetu", "Amina", "12345", PASSWORD))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_PHONE"));
        assertThat(count("users")).isZero();
    }
}
