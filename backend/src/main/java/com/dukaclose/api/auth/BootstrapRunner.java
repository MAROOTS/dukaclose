// auth/BootstrapRunner.java
package com.dukaclose.api.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Only exists when duka.bootstrap.enabled=true. A missing setting stops the start-up with a clear error. */
@Component
@ConditionalOnProperty(name = "duka.bootstrap.enabled", havingValue = "true")
@RequiredArgsConstructor
class BootstrapRunner implements ApplicationRunner {

    private final BootstrapService bootstrap;

    @Value("${duka.bootstrap.business-name}") private String businessName;
    @Value("${duka.bootstrap.owner-name}") private String ownerName;
    @Value("${duka.bootstrap.owner-phone}") private String ownerPhone;
    @Value("${duka.bootstrap.owner-password}") private String ownerPassword;

    @Override
    public void run(ApplicationArguments args) {
        bootstrap.createFirstOwner(businessName, ownerName, ownerPhone, ownerPassword);
    }
}