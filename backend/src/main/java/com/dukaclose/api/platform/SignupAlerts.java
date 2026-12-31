package com.dukaclose.api.platform;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Emails the platform owner when a shop signs up, so nobody waits days to be approved. It looks once a minute for
 * signups not yet alerted, instead of sending during the signup itself: a slow or broken mail server can then never
 * hold up or fail a signup, and an alert that could not be sent is still there for the next try.
 * Switched off while DUKA_ALERT_EMAIL is empty.
 */
@Component
public class SignupAlerts {

    private static final Logger log = LoggerFactory.getLogger(SignupAlerts.class);
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);
    /** One email holds at most this many shops. The rest go in the next one, a minute later. */
    static final int MAX_PER_EMAIL = 20;
    /** A shop that did not need approval is only news for a while, for when alerts are switched on late. */
    static final Duration STILL_NEWS = Duration.ofDays(2);
    static final Duration LONGEST_WAIT = Duration.ofHours(1);

    record NewShop(UUID id, String name, String owner, String phone, String plan, boolean waiting, Instant signedUpAt) {}

    private final JdbcTemplate jdbc;
    private final JavaMailSender mail;
    private final Clock clock;
    private final String from;
    private final String[] to;
    private final String appUrl;

    // Only the scheduler's thread touches these
    private boolean connectionChecked;
    private int failures;
    private Instant notBefore = Instant.MIN;

    public SignupAlerts(JdbcTemplate jdbc, JavaMailSender mail, Clock systemClock,
                        @Value("${duka.alerts.from:}") String from,
                        @Value("${duka.alerts.email:}") String to,
                        @Value("${duka.app-url:}") String appUrl) {
        this.jdbc = jdbc;
        this.mail = mail;
        this.clock = systemClock;
        this.from = from.trim();
        this.to = Stream.of(to.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toArray(String[]::new);
        this.appUrl = appUrl;
        if (this.to.length == 0) {
            log.info("Signup alerts are off: DUKA_ALERT_EMAIL is not set");
        }
    }

    @Scheduled(initialDelay = 15_000, fixedDelay = 60_000)
    void run() {
        Instant now = Instant.now(clock);
        if (to.length == 0 || now.isBefore(notBefore)) {
            return;
        }
        try {
            checkConnectionOnce();
            sendNew(now);
            failures = 0;
        } catch (Exception e) {
            // Waits longer each time: a mail service may block a sender who keeps trying a wrong key
            failures++;
            Duration wait = Duration.ofMinutes(1L << Math.min(failures, 6));
            notBefore = now.plus(wait.compareTo(LONGEST_WAIT) > 0 ? LONGEST_WAIT : wait);
            log.error("Signup alerts are NOT working, next try at {}: {}", notBefore, e.toString());
        }
    }

    /** Says in the log, right after a deploy, whether the mail settings work: not days later, at the first signup. */
    private void checkConnectionOnce() throws Exception {
        if (!connectionChecked && mail instanceof JavaMailSenderImpl real) {
            real.testConnection();
            log.info("Signup alerts are on: the mail server accepted our login");
        }
        connectionChecked = true;
    }

    private void sendNew(Instant now) {
        List<NewShop> shops = notAlerted(now);
        if (shops.isEmpty()) {
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(shops.size() == 1
                ? "New shop: " + shops.getFirst().name()
                : shops.size() + " new shops signed up");
        message.setText(shops.stream().map(this::describe).collect(Collectors.joining("\n\n----------\n\n")));
        mail.send(message);

        // Marked only once it is sent. If this fails you get the same email twice, which beats never getting it.
        OffsetDateTime sentAt = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        for (NewShop shop : shops) {
            jdbc.update("update business_subscriptions set signup_alerted_at = ? where business_id = ?", sentAt, shop.id());
        }
        log.info("Signup alert sent for {} new shop(s)", shops.size());
    }

    private List<NewShop> notAlerted(Instant now) {
        return jdbc.query("""
                select b.id, b.name, o.display_name, o.login_identifier, p.name as plan, s.state_override, s.created_at
                  from business_subscriptions s
                  join businesses b on b.id = s.business_id
                  join plans p on p.id = s.plan_id
                  join lateral (select u.display_name, u.login_identifier
                                  from business_memberships m join users u on u.id = m.user_id
                                 where m.business_id = b.id and m.role = 'OWNER'
                                 order by m.created_at limit 1) o on true
                 where s.signup_source = 'SELF' and s.signup_alerted_at is null
                   and (s.state_override = 'PENDING' or (s.state_override is null and s.created_at > ?))
                 order by s.created_at, b.id
                 limit ?""",
                (rs, i) -> {
                    Timestamp signedUp = rs.getTimestamp("created_at");
                    return new NewShop(rs.getObject("id", UUID.class), oneLine(rs.getString("name")),
                            oneLine(rs.getString("display_name")), rs.getString("login_identifier"), rs.getString("plan"),
                            "PENDING".equals(rs.getString("state_override")), signedUp.toInstant());
                },
                OffsetDateTime.ofInstant(now.minus(STILL_NEWS), ZoneOffset.UTC), MAX_PER_EMAIL);
    }

    private String describe(NewShop shop) {
        return """
                %s %s

                Owner: %s
                Phone: %s
                WhatsApp: https://wa.me/%s
                Plan: %s
                Signed up: %s

                %s: %s/platform/clients/%s""".formatted(
                shop.name(), shop.waiting() ? "is waiting for your approval." : "signed up and started the free trial.",
                shop.owner(), shop.phone(), shop.phone().replaceAll("\\D", ""), shop.plan(),
                WHEN.format(shop.signedUpAt().atZone(NAIROBI)),
                shop.waiting() ? "Approve or decline" : "See the client", appUrl, shop.id());
    }

    /** A stranger typed these names. Kept to one line, they cannot add a header or fake a line of the email. */
    private static String oneLine(String typed) {
        return typed.replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ").trim();
    }
}
