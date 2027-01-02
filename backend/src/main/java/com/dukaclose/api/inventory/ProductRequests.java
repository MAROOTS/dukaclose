package com.dukaclose.api.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** What the product endpoints take. Pieces are whole numbers: BigDecimal lets 1.5 be refused instead of cut to 1. */
public final class ProductRequests {
    private ProductRequests() {}

    /** One size and colour. At least one of the two. quantity is what is on this shop's shelf now, if anything. */
    public record Variant(
            @Size(max = Product.MAX_SIZE) @Pattern(regexp = "[^,]*") String size,
            @Size(max = Product.MAX_COLOUR) @Pattern(regexp = "[^,]*") String colour,
            @PositiveOrZero @Digits(integer = 8, fraction = 0) BigDecimal quantity) {}

    /** The prices go to every shop of the business, and the stock to the shop in the address. */
    public record Create(
            @NotNull UUID requestId,
            @NotBlank @Size(max = Product.MAX_NAME) String name,
            @PositiveOrZero @Max(1_000_000_000L) Long priceMinor,
            @Positive @Max(1_000_000_000L) Long lowestPriceMinor,
            @PositiveOrZero @Max(1_000_000_000L) Long costEachMinor,
            @NotEmpty @Size(max = 100) List<@NotNull @Valid Variant> variants) {}

    public record AddVariants(
            @PositiveOrZero @Max(1_000_000_000L) Long costEachMinor,
            @NotEmpty @Size(max = 100) List<@NotNull @Valid Variant> variants) {}

    /** One price for every size and colour in this shop. Without a lowest price it is fixed. */
    public record SetPrice(
            @NotNull @PositiveOrZero @Max(1_000_000_000L) Long priceMinor,
            @Positive @Max(1_000_000_000L) Long lowestPriceMinor) {}

    public record DeliveryLine(@NotNull UUID itemId, @NotNull @Positive @Digits(integer = 8, fraction = 0) BigDecimal quantity) {}

    public record Delivery(
            @NotNull UUID requestId,
            @NotNull @PositiveOrZero @Max(1_000_000_000L) Long costEachMinor,
            @NotEmpty @Size(max = 200) List<@NotNull @Valid DeliveryLine> lines) {}
}
