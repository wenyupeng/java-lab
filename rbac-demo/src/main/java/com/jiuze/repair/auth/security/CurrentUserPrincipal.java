package com.jiuze.repair.auth.security;

import com.jiuze.repair.identity.domain.DataScope;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CurrentUserPrincipal(
        UUID id,
        UUID sessionId,
        String username,
        String displayName,
        boolean mustChangePassword,
        List<String> roles,
        Map<String, DataScope> permissions) {

    public boolean hasPermission(String code) {
        return permissions.containsKey(code);
    }

    public DataScope scope(String code) {
        return permissions.get(code);
    }
}
