package com.dukaclose.api.platform;

import java.time.LocalDate;

/** The few facts the state is worked out from. stateOverride is PENDING, SUSPENDED, CANCELLED or null. */
public record SubscriptionFacts(boolean billingExempt, String stateOverride, LocalDate trialEndsOn, LocalDate paidUntil) {}
