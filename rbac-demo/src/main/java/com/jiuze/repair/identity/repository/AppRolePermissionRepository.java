package com.jiuze.repair.identity.repository;

import com.jiuze.repair.identity.domain.AppRolePermission;
import com.jiuze.repair.identity.domain.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AppRolePermissionRepository extends JpaRepository<AppRolePermission, RolePermissionId> {
    List<AppRolePermission> findByIdRoleId(UUID roleId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AppRolePermission rp where rp.id.roleId = :roleId")
    void deleteByIdRoleId(@Param("roleId") UUID roleId);

    @Query(
            """
                    select distinct new com.jiuze.repair.identity.repository.GrantedPermission(p.code, rp.dataScope)
                    from AppUser u, AppUserRole ur, AppRole r, AppRolePermission rp, AppPermission p
                    where u.id = :userId and u.enabled = true
                      and ur.id.userId = u.id and ur.id.roleId = r.id and r.enabled = true
                      and rp.id.roleId = r.id and rp.id.permissionId = p.id
                    """)
    List<GrantedPermission> findCurrentGrantsByUserId(@Param("userId") UUID userId);
}
