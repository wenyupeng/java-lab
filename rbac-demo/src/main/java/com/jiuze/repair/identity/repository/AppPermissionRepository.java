package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.AppPermission;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppPermissionRepository extends JpaRepository<AppPermission, UUID> {
    Optional<AppPermission> findByCode(String code);
}
