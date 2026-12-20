package com.dukaclose.api.platform;

import com.dukaclose.api.common.ApiError;
import com.dukaclose.api.common.ApiException;
import org.springframework.http.HttpStatus;

/** What a client is told when their subscription does not allow a request. One wording, used everywhere. */
public final class SubscriptionRefusal {

    public static final String READ_ONLY = "SUBSCRIPTION_READ_ONLY";
    public static final String INACTIVE = "SUBSCRIPTION_INACTIVE";

    private SubscriptionRefusal() {}

    public static ApiError of(SubscriptionState state) {
        return switch (state) {
            case READ_ONLY -> new ApiError(READ_ONLY, "Your subscription has ended. You can still look at your records "
                    + "and close today, but nothing new can be recorded until it is renewed.");
            case PENDING -> new ApiError(INACTIVE, "Your account is waiting for approval. We will call you soon.");
            case CANCELLED -> new ApiError(INACTIVE, "This account has been closed. Contact Duka Close to open it again.");
            default -> new ApiError(INACTIVE, "This account is switched off. Contact Duka Close to switch it back on.");
        };
    }

    public static ApiException exception(SubscriptionState state) {
        ApiError error = of(state);
        return new ApiException(HttpStatus.FORBIDDEN, error.code(), error.message());
    }
}
