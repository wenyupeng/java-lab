package com.jiuze.repair.auth.api;

import java.util.List;
import java.util.UUID;

public record CurrentUserView(
        UUID id,
        String username,
        String displayName,
        List<String> roles,
        List<PermissionView> permissions,
        boolean mustChangePassword) {}
