package com.jiuze.repair.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "app_permissions")
public class AppPermission {

    @Id private UUID id;

    @Column(name = "code", nullable = false, length = 80, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "supports_assigned", nullable = false)
    private boolean supportsAssigned;

    protected AppPermission() {}

    public AppPermission(UUID id, String code, String name, boolean supportsAssigned) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.supportsAssigned = supportsAssigned;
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

    public boolean isSupportsAssigned() {
        return supportsAssigned;
    }
}
