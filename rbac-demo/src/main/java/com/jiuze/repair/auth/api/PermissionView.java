package com.jiuze.repair.auth.api;

import com.jiuze.repair.identity.domain.DataScope;

public record PermissionView(String code, DataScope scope) {}
