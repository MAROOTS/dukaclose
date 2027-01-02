package com.dukaclose.api.inventory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    List<Product> findByBusinessId(UUID businessId);
    Optional<Product> findByBusinessIdAndNameIgnoreCase(UUID businessId, String name);
    Optional<Product> findByBusinessIdAndRequestId(UUID businessId, UUID requestId);
    Optional<Product> findByIdAndBusinessId(UUID id, UUID businessId);
}
