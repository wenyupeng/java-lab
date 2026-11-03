package com.jiuze.repair.identity.api;

import com.jiuze.repair.identity.domain.DataScope;
import java.util.UUID;

public record RoleGrantView(
        UUID permissionId, String permissionCode, String permissionName, DataScope dataScope) {}
