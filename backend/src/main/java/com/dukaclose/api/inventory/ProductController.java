package com.dukaclose.api.inventory;

import com.dukaclose.api.auth.AppUserDetails;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Things sold in sizes and colours. Owner-only. Reading them is the shop's normal inventory list. */
@RestController
@RequestMapping("/api/v1/shops/{shopId}/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService products;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID shopId,
                                  @Valid @RequestBody ProductRequests.Create body) {
        return products.create(me.userId(), shopId, body);
    }

    @PostMapping("/{productId}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse addVariants(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID shopId,
                                       @PathVariable UUID productId, @Valid @RequestBody ProductRequests.AddVariants body) {
        return products.addVariants(me.userId(), shopId, productId, body);
    }

    @PutMapping("/{productId}/price")
    public ProductResponse setPrice(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID shopId,
                                    @PathVariable UUID productId, @Valid @RequestBody ProductRequests.SetPrice body) {
        return products.setPrice(me.userId(), shopId, productId, body);
    }

    @PostMapping("/{productId}/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse receive(@AuthenticationPrincipal AppUserDetails me, @PathVariable UUID shopId,
                                   @PathVariable UUID productId, @Valid @RequestBody ProductRequests.Delivery body) {
        return products.receive(me.userId(), shopId, productId, body);
    }
}
