package com.jiuze.repair.identity.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record UserView(
        UUID id,
        String username,
        String displayName,
        boolean enabled,
        boolean mustChangePassword,
        List<String> roles,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        long version) {}
