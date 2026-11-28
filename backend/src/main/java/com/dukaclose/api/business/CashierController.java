// CashierController.java
package com.dukaclose.api.business;

import com.dukaclose.api.auth.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CashierController {

    private final CashierService cashiers;
    private final StaffService staff;

    @PostMapping("/businesses/{businessId}/cashiers")
    @ResponseStatus(HttpStatus.CREATED)
    public CashierResponse create(@AuthenticationPrincipal AppUserDetails me,
                                  @PathVariable UUID businessId,
                                  @Valid @RequestBody CreateCashierRequest body) {
        return cashiers.create(me.userId(), businessId, body);
    }

    @GetMapping("/shops/{shopId}/cashiers")
    public List<CashierResponse> list(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID shopId) {
        return cashiers.listForShop(me.userId(), shopId);
    }

    @PostMapping("/shops/{shopId}/cashiers/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@AuthenticationPrincipal AppUserDetails me,
                       @PathVariable UUID shopId, @PathVariable UUID userId) {
        cashiers.assign(me.userId(), shopId, userId);
    }

    @DeleteMapping("/shops/{shopId}/cashiers/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unassign(@AuthenticationPrincipal AppUserDetails me,
                         @PathVariable UUID shopId, @PathVariable UUID userId) {
        cashiers.unassign(me.userId(), shopId, userId);
    }

    @GetMapping("/businesses/{businessId}/cashiers")
    public List<StaffService.StaffMember> staff(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId) {
        return staff.list(me.userId(), businessId);
    }

    @PostMapping("/businesses/{businessId}/cashiers/{userId}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                              @PathVariable UUID userId, @Valid @RequestBody ResetPasswordRequest body) {
        staff.resetPassword(me.userId(), businessId, userId, body.newPassword());
    }

    @PostMapping("/businesses/{businessId}/cashiers/{userId}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                           @PathVariable UUID userId) {
        staff.deactivate(me.userId(), businessId, userId);
    }

    @PostMapping("/businesses/{businessId}/cashiers/{userId}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activate(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID businessId,
                         @PathVariable UUID userId) {
        staff.activate(me.userId(), businessId, userId);
    }
}