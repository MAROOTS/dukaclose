package com.dukaclose.api.inventory;

import java.util.UUID;

/** variants: how many sizes and colours this touched. quantity: how many pieces went into stock. */
public record ProductResponse(UUID id, String name, int variants, long quantity) {}
