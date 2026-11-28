package com.dukaclose.api.auth;

import com.dukaclose.api.business.*;
import com.dukaclose.api.common.PhoneNumbers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BootstrapService {

    private final UserRepository users;
    private final BusinessRepository businesses;
    private final BusinessMembershipRepository memberships;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;

    /** Creates the very first business and owner. Does nothing once any user exists, so it is safe to leave switched on. */
    @Transactional
    public boolean createFirstOwner(String businessName, String ownerName, String rawPhone, String password) {
        if (users.count() > 0) {
            log.warn("Bootstrap skipped: users already exist. Remove the DUKA_BOOTSTRAP_* settings.");
            return false;
        }
        String phone = PhoneNumbers.normalise(rawPhone);
        policy.check(password, ownerName, phone);

        Business business = businesses.save(new Business(businessName.trim()));
        User owner = new User(ownerName.trim(), phone, encoder.encode(password));
        owner.requirePasswordChange();                      // the setup password is only good for the first sign-in
        users.save(owner);
        memberships.save(new BusinessMembership(business.getId(), owner.getId(), Role.OWNER));

        log.info("First owner created for \"{}\" (phone ending {}). Remove the DUKA_BOOTSTRAP_* settings and restart.",
                business.getName(), phone.substring(phone.length() - 3));
        return true;
    }
}