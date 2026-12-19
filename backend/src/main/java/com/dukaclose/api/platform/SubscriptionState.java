package com.dukaclose.api.platform;

/** Where a client stands. Worked out from dates and one manual override, never stored. */
public enum SubscriptionState {
    PENDING,      // signed up, waiting for the platform owner
    TRIAL,        // free trial running
    ACTIVE,       // paid up (or never billed)
    GRACE,        // the trial or payment ran out recently: everything still works, with a banner
    READ_ONLY,    // grace is over: look at everything and close the day, record nothing new
    SUSPENDED,    // switched off by the platform owner
    CANCELLED;    // the client left

    public AccessLevel access() {
        return switch (this) {
            case TRIAL, ACTIVE, GRACE -> AccessLevel.FULL;
            case READ_ONLY -> AccessLevel.READ_ONLY;
            case PENDING, SUSPENDED, CANCELLED -> AccessLevel.NONE;
        };
    }
}
