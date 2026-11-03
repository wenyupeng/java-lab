package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.DataScope;

// Keep scope attached to its permission; never compute one global user scope.
public record GrantedPermission(String code, DataScope dataScope) {}
