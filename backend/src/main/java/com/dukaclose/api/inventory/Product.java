package com.dukaclose.api.inventory;

import com.dukaclose.api.common.BaseEntity;
import jakarta.persistence.*;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Something sold in sizes or colours. It holds no stock itself: each size and colour is an Item that points here. */
@Entity
@Table(name = "products")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

    public static final int MAX_NAME = 60;
    public static final int MAX_SIZE = 20;
    public static final int MAX_COLOUR = 30;

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    @Column(nullable = false)
    private UUID requestId;

    public Product(UUID businessId, String name, UUID requestId) {
        this.businessId = businessId;
        this.name = name;
        this.requestId = requestId;
    }

    /** "Nike Air, 42, Black": the full name of one size and colour, used everywhere an item's name is shown. */
    static String itemName(String product, String size, String colour) {
        return product + (size == null ? "" : ", " + size) + (colour == null ? "" : ", " + colour);
    }

    /** Trimmed, single spaces, and null when nothing is left. */
    static String clean(String text) {
        String t = text == null ? "" : text.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }
}
