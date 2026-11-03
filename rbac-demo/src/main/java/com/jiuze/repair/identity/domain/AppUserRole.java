package com.jiuze.repair.identity.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "app_user_roles")
public class AppUserRole {

    @EmbeddedId private UserRoleId id;

    protected AppUserRole() {}

    public AppUserRole(UUID userId, UUID roleId) {
        this.id = new UserRoleId(userId, roleId);
    }

    public UserRoleId getId() {
        return id;
    }
}
