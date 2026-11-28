package com.dukaclose.api.auth;

import com.dukaclose.api.common.BaseEntity;
import com.dukaclose.api.common.RecordStatus;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    @Column(nullable = false, length = 120)
    private String displayName;

    @Column(nullable = false, length = 40)
    private String loginIdentifier;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Column(nullable = false)
    private boolean mustChangePassword;

    /** Goes up whenever every session of this person must end. */
    @Column(nullable = false)
    private int sessionVersion;

    private Instant passwordChangedAt;

    public User(String displayName, String loginIdentifier, String passwordHash) {
        this.displayName = displayName;
        this.loginIdentifier = loginIdentifier;
        this.passwordHash = passwordHash;
    }

    /** For a temporary password someone else chose: it works once, to sign in and pick a real one. */
    public void requirePasswordChange() {
        this.mustChangePassword = true;
    }

    public void changePassword(String hash) {
        this.passwordHash = hash;
        this.mustChangePassword = false;
        this.sessionVersion++;
        this.passwordChangedAt = Instant.now();
    }

    public void resetPassword(String hash) {
        this.passwordHash = hash;
        this.mustChangePassword = true;
        this.sessionVersion++;
        this.passwordChangedAt = Instant.now();
    }

    public void deactivate() {
        this.status = RecordStatus.INACTIVE;
        this.sessionVersion++;
    }

    public void activate() {
        this.status = RecordStatus.ACTIVE;
    }
}