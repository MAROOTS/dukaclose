package com.dukaclose.api.platform;

import com.dukaclose.api.auth.AppUserDetails;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** For the client's own screens: the banner ("3 days of trial left") and why something is refused. */
@RestController
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptions;

    @GetMapping("/api/v1/businesses/{businessId}/subscription")
    public SubscriptionService.SubscriptionView subscription(@AuthenticationPrincipal AppUserDetails me,
                                                            @PathVariable UUID businessId) {
        return subscriptions.view(me.userId(), businessId);
    }
}
