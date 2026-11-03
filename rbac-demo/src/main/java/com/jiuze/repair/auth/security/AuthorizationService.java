package com.jiuze.repair.auth.security;

import com.jiuze.repair.auth.api.AuthException;
import com.jiuze.repair.identity.domain.DataScope;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

    public DataScope require(CurrentUserPrincipal principal, String permission) {
        if (principal.mustChangePassword()) {
            throw AuthException.forbidden("PASSWORD_CHANGE_REQUIRED", "请先修改初始密码");
        }
        DataScope scope = principal.scope(permission);
        if (scope == null) throw AuthException.forbidden("PERMISSION_DENIED", "没有执行此操作的权限");
        return scope;
    }

    public void requireAny(CurrentUserPrincipal principal, String... permissions) {
        if (principal.mustChangePassword()) {
            throw AuthException.forbidden("PASSWORD_CHANGE_REQUIRED", "请先修改初始密码");
        }
        for (String permission : permissions) {
            if (principal.hasPermission(permission)) return;
        }
        throw AuthException.forbidden("PERMISSION_DENIED", "没有执行此操作的权限");
    }
}
