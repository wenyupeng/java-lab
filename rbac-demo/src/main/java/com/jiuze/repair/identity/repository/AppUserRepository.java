package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.AppUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    @Query(
            """
                    select u from AppUser u
                    where (:enabled is null or u.enabled = :enabled)
                      and (lower(u.username) like lower(concat('%', :keyword, '%'))
                        or lower(u.displayName) like lower(concat('%', :keyword, '%')))
                    """)
    Page<AppUser> search(@Param("keyword") String keyword, @Param("enabled") Boolean enabled, Pageable pageable);

    @Query(
            """
                    select distinct u from AppUser u, AppUserRole ur, AppRole r
                    where u.enabled = true and ur.id.userId = u.id and ur.id.roleId = r.id
                      and r.enabled = true and r.code = :roleCode
                    order by u.displayName
                    """)
    java.util.List<AppUser> findEnabledByRoleCode(@Param("roleCode") String roleCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> findByIdForUpdate(@Param("id") UUID id);
}
