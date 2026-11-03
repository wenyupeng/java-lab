package com.jiuze.repair.identity.api;

import jakarta.validation.constraints.NotNull;
import java.util.Set;
import java.util.UUID;

public record SetUserRolesRequest(@NotNull Set<UUID> roleIds, long version) {}
