package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.api.CurrentUserView;
import com.jiuze.repair.auth.api.PermissionView;
import com.jiuze.repair.identity.domain.AppUser;
import com.jiuze.repair.identity.domain.DataScope;
import com.jiuze.repair.identity.repository.AppRolePermissionRepository;
import com.jiuze.repair.identity.repository.AppUserRoleRepository;
import com.jiuze.repair.identity.repository.GrantedPermission;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class AuthUserViewFactory {

    private final AppUserRoleRepository userRoles;
    private final AppRolePermissionRepository grants;

    public AuthUserViewFactory(AppUserRoleRepository userRoles, AppRolePermissionRepository grants) {
        this.userRoles = userRoles;
        this.grants = grants;
    }

    @Transactional(readOnly = true)
    public CurrentUserView create(AppUser user) {
        List<String> roles = userRoles.findEnabledRoleCodesByUserId(user.getId());
        Map<String, DataScope> merged = merge(grants.findCurrentGrantsByUserId(user.getId()));
        List<PermissionView> permissions = merged.entrySet().stream()
                .map(entry -> new PermissionView(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(PermissionView::code))
                .toList();
        return new CurrentUserView(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                List.copyOf(roles),
                permissions,
                user.isMustChangePassword());
    }

    public static Map<String, DataScope> merge(List<GrantedPermission> grants) {
        return getStringDataScopeMap(grants);
    }

    public static Map<String, DataScope> getStringDataScopeMap(List<GrantedPermission> grants) {
        Map<String, DataScope> result = new LinkedHashMap<>();
        for (GrantedPermission grant : grants) {
            result.merge(
                    grant.code(),
                    grant.dataScope(),
                    (left, right) ->
                            left == DataScope.ALL || right == DataScope.ALL
                                    ? DataScope.ALL
                                    : DataScope.ASSIGNED);
        }
        return result;
    }
}
