// UpdateShopItemRequest.java
package com.dukaclose.api.inventory;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** lowestPriceMinor is how far a customer may bargain. Without it the price is fixed. */
public record UpdateShopItemRequest(
        @NotNull @PositiveOrZero @Max(1_000_000_000L) Long priceMinor,
        @Positive @Max(1_000_000_000L) Long lowestPriceMinor,
        @NotNull @DecimalMin("0") @DecimalMax("99999999") BigDecimal reorderLevel) {}