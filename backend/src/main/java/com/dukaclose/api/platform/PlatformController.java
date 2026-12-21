package com.dukaclose.api.platform;

import com.dukaclose.api.auth.AppUserDetails;
import com.dukaclose.api.business.ResetPasswordRequest;
import com.dukaclose.api.common.ReasonRequest;
import com.dukaclose.api.platform.PlatformViews.ClientDetail;
import com.dukaclose.api.platform.PlatformViews.ClientSummary;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** The platform console's API. Platform admins only: PlatformService checks on every call. */
@RestController
@RequestMapping("/api/v1/platform")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformService platform;

    @GetMapping("/clients")
    public List<ClientSummary> clients(@AuthenticationPrincipal AppUserDetails me) {
        return platform.clients(me.userId());
    }

    @GetMapping("/clients/waiting")
    public Map<String, Integer> waiting(@AuthenticationPrincipal AppUserDetails me) {
        return Map.of("count", platform.waitingCount(me.userId()));
    }

    @GetMapping("/clients/{businessId}")
    public ClientDetail client(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId) {
        return platform.client(me.userId(), businessId);
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDetail create(@AuthenticationPrincipal AppUserDetails me,
                               @Valid @RequestBody PlatformRequests.CreateClient body) {
        return platform.createClient(me.userId(), body);
    }

    @PostMapping("/clients/{businessId}/approve")
    public ClientDetail approve(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId) {
        return platform.approve(me.userId(), businessId);
    }

    @PostMapping("/clients/{businessId}/decline")
    public ClientDetail decline(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                @Valid @RequestBody ReasonRequest body) {
        return platform.decline(me.userId(), businessId, body.reason());
    }

    @PutMapping("/clients/{businessId}/plan")
    public ClientDetail changePlan(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                   @Valid @RequestBody PlatformRequests.ChangePlan body) {
        return platform.changePlan(me.userId(), businessId, body.planCode());
    }

    @PostMapping("/clients/{businessId}/trial-extensions")
    public ClientDetail extendTrial(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                    @Valid @RequestBody PlatformRequests.ExtendTrial body) {
        return platform.extendTrial(me.userId(), businessId, body.days());
    }

    @PostMapping("/clients/{businessId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDetail recordPayment(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                      @Valid @RequestBody PlatformRequests.RecordPayment body) {
        return platform.recordPayment(me.userId(), businessId, body);
    }

    @PostMapping("/clients/{businessId}/suspend")
    public ClientDetail suspend(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                @Valid @RequestBody ReasonRequest body) {
        return platform.suspend(me.userId(), businessId, body.reason());
    }

    @PostMapping("/clients/{businessId}/cancel")
    public ClientDetail cancel(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                               @Valid @RequestBody ReasonRequest body) {
        return platform.cancel(me.userId(), businessId, body.reason());
    }

    @PostMapping("/clients/{businessId}/reactivate")
    public ClientDetail reactivate(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId) {
        return platform.reactivate(me.userId(), businessId);
    }

    @PostMapping("/clients/{businessId}/owners/{userId}/reset-password")
    public ClientDetail resetOwnerPassword(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                                           @PathVariable UUID userId, @Valid @RequestBody ResetPasswordRequest body) {
        return platform.resetOwnerPassword(me.userId(), businessId, userId, body.newPassword());
    }

    @PutMapping("/clients/{businessId}/notes")
    public ClientDetail notes(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                              @Valid @RequestBody PlatformRequests.Notes body) {
        return platform.setNotes(me.userId(), businessId, body.notes());
    }

    @GetMapping("/plans")
    public List<PlatformViews.Plan> plans(@AuthenticationPrincipal AppUserDetails me) {
        return platform.plans(me.userId());
    }

    @PutMapping("/plans/{code}")
    public List<PlatformViews.Plan> updatePlan(@AuthenticationPrincipal AppUserDetails me, @PathVariable String code,
                                               @Valid @RequestBody PlatformRequests.UpdatePlan body) {
        return platform.updatePlan(me.userId(), code, body);
    }

    @GetMapping("/settings")
    public Map<String, String> settings(@AuthenticationPrincipal AppUserDetails me) {
        return platform.settings(me.userId());
    }

    @PutMapping("/settings/{key}")
    public Map<String, String> updateSetting(@AuthenticationPrincipal AppUserDetails me, @PathVariable String key,
                                             @Valid @RequestBody PlatformRequests.UpdateSetting body) {
        return platform.updateSetting(me.userId(), key, body.value());
    }

    @GetMapping("/events")
    public List<PlatformViews.Event> events(@AuthenticationPrincipal AppUserDetails me,
                                            @RequestParam(required = false) UUID businessId,
                                            @RequestParam(defaultValue = "50") int limit) {
        return platform.events(me.userId(), businessId, limit);
    }
}
