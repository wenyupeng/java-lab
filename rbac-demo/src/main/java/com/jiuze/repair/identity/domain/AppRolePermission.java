package com.jiuze.repair.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * Although we can use @ManyToMany here, but when it comes to the dataScope, it would a little complex, you need to consider
 * many things, So use @EmbeddedId here is a better way to represent the relationship between role and permission
 */
@Entity
@Table(name = "app_role_permissions")
public class AppRolePermission {

    @EmbeddedId private RolePermissionId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_scope", nullable = false, length = 16)
    private DataScope dataScope;

    protected AppRolePermission() {}

    public AppRolePermission(UUID roleId, UUID permissionId, DataScope dataScope) {
        this.id = new RolePermissionId(roleId, permissionId);
        this.dataScope = Objects.requireNonNull(dataScope);
    }

    public RolePermissionId getId() {
        return id;
    }

    public DataScope getDataScope() {
        return dataScope;
    }
}
