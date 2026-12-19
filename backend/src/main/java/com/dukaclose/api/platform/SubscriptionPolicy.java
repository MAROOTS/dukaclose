package com.dukaclose.api.platform;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

/**
 * The only place that decides what a client's subscription means. Pure rules, no database, so every
 * boundary can be tested to the day. Anything it does not understand is treated as the safest answer: switched off.
 */
public final class SubscriptionPolicy {

    private SubscriptionPolicy() {}

    private static final String UUID = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
    /** The evening close must always be possible: counting the drawer and closing the open day. */
    private static final Pattern CLOSE_FLOW =
            Pattern.compile("^/api/v1/shops/" + UUID + "/days/current/(cash-counts|close)$");

    public static SubscriptionState stateOf(SubscriptionFacts facts, LocalDate today, int graceDays) {
        if (facts == null) return SubscriptionState.SUSPENDED;                       // no record: never assume access
        if (facts.stateOverride() != null) {
            return switch (facts.stateOverride()) {
                case "PENDING" -> SubscriptionState.PENDING;
                case "SUSPENDED" -> SubscriptionState.SUSPENDED;
                case "CANCELLED" -> SubscriptionState.CANCELLED;
                default -> SubscriptionState.SUSPENDED;
            };
        }
        if (facts.billingExempt()) return SubscriptionState.ACTIVE;

        LocalDate paid = facts.paidUntil();
        LocalDate trial = facts.trialEndsOn();
        if (paid != null && !today.isAfter(paid)) return SubscriptionState.ACTIVE;
        if (trial != null && !today.isAfter(trial)) return SubscriptionState.TRIAL;

        LocalDate covered = latest(paid, trial);
        if (covered == null) return SubscriptionState.READ_ONLY;                     // nothing ever covered this client
        long daysLate = ChronoUnit.DAYS.between(covered, today);
        return daysLate <= Math.max(graceDays, 0) ? SubscriptionState.GRACE : SubscriptionState.READ_ONLY;
    }

    /** The last day this client has paid or been given, or null when there is none. */
    public static LocalDate coveredUntil(SubscriptionFacts facts) {
        return facts == null ? null : latest(facts.paidUntil(), facts.trialEndsOn());
    }

    /** Days left before the next change of state: trial or paid time remaining, or grace remaining. Null if not applicable. */
    public static Long daysLeft(SubscriptionFacts facts, LocalDate today, int graceDays) {
        SubscriptionState state = stateOf(facts, today, graceDays);
        LocalDate covered = coveredUntil(facts);
        if (covered == null) return null;
        return switch (state) {
            case TRIAL, ACTIVE -> facts.billingExempt() ? null : ChronoUnit.DAYS.between(today, covered);
            case GRACE -> Math.max(graceDays, 0) - ChronoUnit.DAYS.between(covered, today);
            default -> null;
        };
    }

    /** May this request go ahead for a client at this access level? */
    public static boolean permits(AccessLevel access, String method, String path) {
        if (access == AccessLevel.FULL) return true;
        String m = method == null ? "" : method.toUpperCase();
        String p = normalise(path);
        if (p == null) return false;
        boolean signOut = m.equals("POST") && p.equals("/api/v1/auth/logout");
        boolean whoAmI = m.equals("GET") && p.equals("/api/v1/me");
        if (access == AccessLevel.NONE) return signOut || whoAmI;

        // READ_ONLY: look at anything, change only the password, sign out, and finish the evening close
        if (m.equals("GET") || m.equals("HEAD") || m.equals("OPTIONS")) return true;
        if (signOut || (m.equals("POST") && p.equals("/api/v1/auth/change-password"))) return true;
        return m.equals("POST") && CLOSE_FLOW.matcher(p).matches();
    }

    private static String normalise(String path) {
        if (path == null || path.isEmpty()) return null;
        if (path.contains("..") || path.contains(";") || path.contains("%") || path.contains("//")) return null;
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static LocalDate latest(LocalDate a, LocalDate b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }
}
