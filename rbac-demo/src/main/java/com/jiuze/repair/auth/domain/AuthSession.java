package com.jiuze.repair.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "auth_sessions")
public class AuthSession {

    @Id private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "revoked_at", nullable = true)
    private OffsetDateTime revokedAt;

    @Column(name = "revocation_reason", nullable = true, length = 80)
    private String revocationReason;

    @Version private long version;

    protected AuthSession() {}

    public AuthSession(UUID userId, OffsetDateTime createdAt, OffsetDateTime expiresAt) {
        if (!expiresAt.isAfter(createdAt)) throw new IllegalArgumentException("会话过期时间必须晚于创建时间");
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId);
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isActiveAt(OffsetDateTime now) {
        return revokedAt == null && !now.isBefore(createdAt) && now.isBefore(expiresAt);
    }

    public void revoke(OffsetDateTime now, String reason) {
        if (revokedAt == null) {
            this.revokedAt = now;
            this.revocationReason = Objects.requireNonNull(reason);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public OffsetDateTime getRevokedAt() {
        return revokedAt;
    }

    public String getRevocationReason() {
        return revocationReason;
    }

    public long getVersion() {
        return version;
    }
}
