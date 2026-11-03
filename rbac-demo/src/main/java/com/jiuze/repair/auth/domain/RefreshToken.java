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
@Table(name = "auth_refresh_tokens")
public class RefreshToken {

    @Id private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "consumed_at", nullable = true)
    private OffsetDateTime consumedAt;

    @Column(name = "revoked_at", nullable = true)
    private OffsetDateTime revokedAt;

    @Column(name = "parent_token_id", nullable = true, unique = true)
    private UUID parentTokenId;

    @Version private long version;

    protected RefreshToken() {}

    public RefreshToken(
            UUID sessionId,
            String tokenHash,
            OffsetDateTime createdAt,
            OffsetDateTime expiresAt,
            UUID parentTokenId) {
        if (!expiresAt.isAfter(createdAt)) throw new IllegalArgumentException("Token 过期时间必须晚于创建时间");
        if (tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("只允许存储 SHA-256 十六进制 Token 哈希");
        }
        this.id = UUID.randomUUID();
        this.sessionId = Objects.requireNonNull(sessionId);
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.parentTokenId = parentTokenId;
    }

    public boolean isUsableAt(OffsetDateTime now) {
        return consumedAt == null
                && revokedAt == null
                && !now.isBefore(createdAt)
                && now.isBefore(expiresAt);
    }

    public void consume(OffsetDateTime now) {
        if (!isUsableAt(now)) throw new IllegalStateException("Refresh Token 已使用、撤销或过期");
        consumedAt = now;
    }

    public void revoke(OffsetDateTime now) {
        if (revokedAt == null) revokedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public OffsetDateTime getConsumedAt() {
        return consumedAt;
    }

    public OffsetDateTime getRevokedAt() {
        return revokedAt;
    }

    public UUID getParentTokenId() {
        return parentTokenId;
    }

    public long getVersion() {
        return version;
    }
}
