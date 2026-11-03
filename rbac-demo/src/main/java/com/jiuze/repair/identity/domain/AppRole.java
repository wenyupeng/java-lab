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
@Table(name = "app_roles")
public class AppRole {

    @Id private UUID id;

    @Column(name = "code", nullable = false, length = 40, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "built_in", nullable = false)
    private boolean builtIn;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version private long version;

    protected AppRole() {}

    public AppRole(String code, String name) {
        this.id = UUID.randomUUID();
        this.code = Objects.requireNonNull(code).strip().toUpperCase(Locale.ROOT);
        this.name = Objects.requireNonNull(name).strip();
        this.enabled = true;
        this.builtIn = false;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = createdAt;
    }

    public static AppRole builtIn(String code, String name) {
        AppRole role = new AppRole(code, name);
        role.builtIn = true;
        return role;
    }

    public void update(String name, boolean enabled) {
        if ("ADMIN".equals(code) && !enabled) {
            throw new IllegalStateException("不能禁用内置管理员角色");
        }
        this.name = Objects.requireNonNull(name).strip();
        this.enabled = enabled;
        this.updatedAt = OffsetDateTime.now();
    }

    public void touch() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isBuiltIn() {
        return builtIn;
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
}
