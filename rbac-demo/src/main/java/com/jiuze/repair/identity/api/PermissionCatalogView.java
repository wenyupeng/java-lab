package com.jiuze.repair.identity.api;

import java.util.UUID;

public record PermissionCatalogView(UUID id, String code, String name, boolean supportsAssigned) {}
