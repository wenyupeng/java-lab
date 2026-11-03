package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.AppRole;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppRoleRepository extends JpaRepository<AppRole, UUID> {
    Optional<AppRole> findByCode(String code);

    boolean existsByCode(String code);

    // Lock the ADMIN row before changing any ADMIN membership or account status.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AppRole r where r.code = :code")
    Optional<AppRole> findByCodeForUpdate(@Param("code") String code);
}
