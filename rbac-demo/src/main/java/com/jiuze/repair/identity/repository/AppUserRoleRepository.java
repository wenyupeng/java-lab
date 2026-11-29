package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.AppUserRole;
import com.jiuze.repair.identity.domain.UserRoleId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRoleRepository extends JpaRepository<AppUserRole, UserRoleId> {
    List<AppUserRole> findByIdUserId(UUID userId);

    /**
     * clearAutomatically: clear the context of persistenceContext, prevent to use the dirty data
     * flushAutomatically: flush the context of persistenceContext to db, in order to keep the sequence of batch sql
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AppUserRole ur where ur.id.userId = :userId")
    void deleteByIdUserId(@Param("userId") UUID userId);

    boolean existsByIdUserIdAndIdRoleId(UUID userId, UUID roleId);

    @Query(
            """
            select distinct r.code from AppUserRole ur, AppRole r
            where ur.id.userId = :userId and ur.id.roleId = r.id and r.enabled = true
            order by r.code
            """)
    List<String> findEnabledRoleCodesByUserId(@Param("userId") UUID userId);

    @Query(
            """
            select count(u) from AppUser u, AppUserRole ur, AppRole r
            where u.id = ur.id.userId and r.id = ur.id.roleId
              and u.enabled = true and r.enabled = true and r.code = :code
            """)
    long countEnabledUsersByRoleCode(@Param("code") String code);
}
