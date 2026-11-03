package com.jiuze.repair.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "auth_login_attempts")
public class LoginAttempt {

    @Id private UUID id;

    @Column(name = "username_hash", nullable = false, length = 64)
    private String usernameHash;

    @Column(name = "source_hash", nullable = false, length = 64)
    private String sourceHash;

    @Column(name = "attempted_at", nullable = false)
    private OffsetDateTime attemptedAt;

    @Column(name = "successful", nullable = false)
    private boolean successful;

    protected LoginAttempt() {}

    public LoginAttempt(
            String usernameHash,
            String sourceHash,
            boolean successful,
            OffsetDateTime attemptedAt) {
        this.id = UUID.randomUUID();
        this.usernameHash = usernameHash;
        this.sourceHash = sourceHash;
        this.successful = successful;
        this.attemptedAt = attemptedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getUsernameHash() {
        return usernameHash;
    }

    public String getSourceHash() {
        return sourceHash;
    }

    public OffsetDateTime getAttemptedAt() {
        return attemptedAt;
    }

    public boolean isSuccessful() {
        return successful;
    }
}
