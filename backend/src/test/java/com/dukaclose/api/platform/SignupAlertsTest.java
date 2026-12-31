package com.dukaclose.api.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.dukaclose.api.support.AbstractApiTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.HealthContributor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** The email to the platform owner about a new signup: sent once, never lost, and never in the way of the signup. */
class SignupAlertsTest extends AbstractApiTest {

    static final String FROM = "sender@example.com";

    @Autowired JdbcTemplate jdbc;
    @Autowired SignupService signups;

    JavaMailSender mail;
    Instant now;
    SignupAlerts alerts;

    @BeforeEach
    void world() {
        mail = mock(JavaMailSender.class);
        now = Instant.now();
        alerts = alerts("me@example.com");
    }

    private SignupAlerts alerts(String to) {
        // a clock the test moves by changing "now"
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        return new SignupAlerts(jdbc, mail, clock, FROM, to, "https://app.example");
    }

    private UUID signUp(String shop, String owner, String phone) {
        signups.signup(new SignupService.Signup(shop, owner, phone, "chai-ya-asubuhi-7", "GROWTH", true), "196.201.214.10");
        return jdbc.queryForObject("""
                select m.business_id from business_memberships m join users u on u.id = m.user_id
                 where u.login_identifier = ?""", UUID.class, phone);
    }

    private SimpleMailMessage onlyEmail() {
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, times(1)).send(sent.capture());
        return sent.getValue();
    }

    @Test
    void oneSignupMakesOneEmailWithWhatYouNeedToCallThem() {
        UUID id = signUp("Mama Njeri Duka", "Njeri Wambui", "+254711009002");

        alerts.run();
        now = now.plusSeconds(60);
        alerts.run();                                        // the next minute: nothing new, no second email

        SimpleMailMessage email = onlyEmail();
        assertThat(email.getFrom()).isEqualTo(FROM);
        assertThat(email.getTo()).containsExactly("me@example.com");
        assertThat(email.getSubject()).isEqualTo("New shop: Mama Njeri Duka");
        assertThat(email.getText()).contains("Mama Njeri Duka is waiting for your approval.")
                .contains("Owner: Njeri Wambui").contains("Phone: +254711009002")
                .contains("https://wa.me/254711009002").contains("Plan: Growth")
                .contains("Approve or decline: https://app.example/platform/clients/" + id)
                .doesNotContain("chai-ya-asubuhi-7");
    }

    @Test
    void severalAtOnceShareOneEmailAndSeveralPeopleCanGetIt() {
        signUp("First Duka", "Njeri", "+254711009002");
        signUp("Second Duka", "Otieno", "+254722009003");

        alerts("me@example.com, colleague@example.com").run();

        SimpleMailMessage email = onlyEmail();
        assertThat(email.getTo()).containsExactly("me@example.com", "colleague@example.com");
        assertThat(email.getSubject()).isEqualTo("2 new shops signed up");
        assertThat(email.getText()).contains("First Duka").contains("Second Duka");
    }

    @Test
    void anEmailThatFailsIsTriedAgainLessAndLessOftenUntilItIsSent() {
        signUp("Mama Njeri Duka", "Njeri", "+254711009002");
        doThrow(new MailAuthenticationException("wrong password")).when(mail).send(any(SimpleMailMessage.class));

        alerts.run();                                        // fails: waits 2 minutes
        now = now.plusSeconds(60);
        alerts.run();
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        now = now.plusSeconds(60);
        alerts.run();                                        // fails: waits 4 minutes
        now = now.plusSeconds(180);
        alerts.run();
        verify(mail, times(2)).send(any(SimpleMailMessage.class));

        doNothing().when(mail).send(any(SimpleMailMessage.class));
        now = now.plusSeconds(60);
        alerts.run();
        now = now.plusSeconds(60);
        alerts.run();
        verify(mail, times(3)).send(any(SimpleMailMessage.class));
    }

    @Test
    void itNeverWaitsLongerThanAnHourToTryAgain() {
        signUp("Mama Njeri Duka", "Njeri", "+254711009002");
        doThrow(new MailAuthenticationException("wrong password")).when(mail).send(any(SimpleMailMessage.class));

        for (int i = 1; i <= 10; i++) {
            alerts.run();
            verify(mail, times(i)).send(any(SimpleMailMessage.class));
            now = now.plus(SignupAlerts.LONGEST_WAIT);
        }
    }

    @Test
    void withNoAddressItIsOffAndSwitchingItOnLaterStillTellsYouWhoIsWaiting() {
        UUID waiting = signUp("Waiting Duka", "Njeri", "+254711009002");
        UUID running = signUp("Old News Duka", "Otieno", "+254722009003");
        jdbc.update("update business_subscriptions set created_at = now() - interval '9 days' where business_id in (?, ?)",
                waiting, running);
        jdbc.update("update business_subscriptions set state_override = null where business_id = ?", running);

        alerts(" ").run();
        verify(mail, never()).send(any(SimpleMailMessage.class));

        alerts.run();
        assertThat(onlyEmail().getText()).contains("Waiting Duka").doesNotContain("Old News Duka");
    }

    @Test
    void aSignupThatNeedsNoApprovalIsAnnouncedToo() {
        jdbc.update("update platform_settings set value = 'false' where key = 'require_approval'");
        signUp("Mama Njeri Duka", "Njeri", "+254711009002");

        alerts.run();

        assertThat(onlyEmail().getText()).contains("signed up and started the free trial.").doesNotContain("Approve");
    }

    @Test
    void shopsYouAddedYourselfOrAlreadyTurnedDownAreNotAnnounced() {
        UUID declined = signUp("Declined Duka", "Njeri", "+254711009002");
        jdbc.update("update business_subscriptions set state_override = 'CANCELLED' where business_id = ?", declined);
        UUID byHand = signUp("Added By Hand", "Otieno", "+254722009003");
        jdbc.update("update business_subscriptions set signup_source = 'ADMIN' where business_id = ?", byHand);

        alerts.run();

        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void aNameCannotAddLinesToTheEmail() {
        signUp("Duka\r\nBcc: victim@example.com", "Njeri\nPhone: +254700000000", "+254711009002");

        alerts.run();

        SimpleMailMessage email = onlyEmail();
        assertThat(email.getSubject()).isEqualTo("New shop: Duka Bcc: victim@example.com");
        assertThat(email.getText()).contains("Owner: Njeri Phone: +254700000000\nPhone: +254711009002");
    }

    @Test
    void aMailServerThatIsDownCannotMakeTheAppLookDown() {
        assertThat(context.getBeansOfType(HealthContributor.class)).isNotEmpty()
                .doesNotContainKey("mailHealthContributor");
    }
}
