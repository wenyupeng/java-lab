package com.jiuze.repair.identity.api;

import com.jiuze.repair.identity.domain.DataScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record SetRolePermissionsRequest(@NotNull List<@Valid Grant> permissions, long version) {
    public record Grant(@NotNull UUID permissionId, @NotNull DataScope dataScope) {}
}
