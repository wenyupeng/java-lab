package com.jiuze.repair.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id private UUID id;

    @Column(name = "username", nullable = false, length = 80, unique = true)
    private String username;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version private long version;

    protected AppUser() {}

    public AppUser(String username, String displayName, String passwordHash) {
        this.id = UUID.randomUUID();
        this.username = Objects.requireNonNull(username).strip().toLowerCase(Locale.ROOT);
        this.displayName = Objects.requireNonNull(displayName).strip();
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.enabled = true;
        this.mustChangePassword = true;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = createdAt;
    }

    public static AppUser federated(
            String username, String displayName, String unusablePasswordHash) {
        AppUser user = new AppUser(username, displayName, unusablePasswordHash);
        user.mustChangePassword = false;
        return user;
    }

    public void updateProfile(String displayName, boolean enabled) {
        this.displayName = Objects.requireNonNull(displayName).strip();
        this.enabled = enabled;
        this.updatedAt = OffsetDateTime.now();
    }

    public void changePasswordHash(String passwordHash, boolean mustChangePassword) {
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.mustChangePassword = mustChangePassword;
        this.updatedAt = OffsetDateTime.now();
    }

    public void touch() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }

    public void setUserName(String test) {
        this.username = test.strip().toLowerCase(Locale.ROOT);
    }
}
