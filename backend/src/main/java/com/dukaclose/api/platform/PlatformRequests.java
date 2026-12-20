package com.dukaclose.api.platform;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** What the platform console sends. */
public final class PlatformRequests {

    private PlatformRequests() {}

    /**
     * trialDays: null means the current default. billingExempt: null means billed as usual.
     * The password is temporary: the owner replaces it at their first sign-in.
     */
    public record CreateClient(
            @NotBlank @Size(max = 150) String businessName,
            @NotBlank @Size(max = 120) String ownerName,
            @NotBlank String ownerPhone,
            @NotBlank @Size(min = 8, max = 72) String temporaryPassword,
            @NotBlank String planCode,
            @Min(0) @Max(90) Integer trialDays,
            Boolean billingExempt) {}

    public record ChangePlan(@NotBlank String planCode) {}

    public record ExtendTrial(@Min(1) @Max(90) int days) {}

    /** The paid period is worked out by the server: it starts the day after the client's current cover ends. */
    public record RecordPayment(
            @Positive @Max(100_000_000_000L) long amountMinor,
            @NotBlank @Pattern(regexp = "MPESA|CASH|BANK|OTHER") String method,
            @Size(max = 40) String reference,
            @Min(1) @Max(24) int months,
            @Size(max = 200) String note) {}

    public record Notes(@Size(max = 500) String notes) {}

    /** maxShops null means unlimited; monthlyPriceMinor null means no price set yet. */
    public record UpdatePlan(
            @NotBlank @Size(max = 60) String name,
            @Min(1) Integer maxShops,
            @PositiveOrZero Long monthlyPriceMinor,
            boolean active) {}

    public record UpdateSetting(@NotBlank @Size(max = 100) String value) {}
}
