package com.jiuze.repair.identity.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record RoleView(
        UUID id,
        String code,
        String name,
        boolean enabled,
        boolean builtIn,
        List<RoleGrantView> permissions,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        long version) {}
