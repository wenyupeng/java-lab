package com.jiuze.repair.auth.security;

import com.jiuze.repair.auth.domain.AuthSession;
import com.jiuze.repair.auth.repository.AuthSessionRepository;
import com.jiuze.repair.identity.domain.AppUser;
import com.jiuze.repair.identity.domain.DataScope;
import com.jiuze.repair.identity.repository.AppRolePermissionRepository;
import com.jiuze.repair.identity.repository.AppUserRepository;
import com.jiuze.repair.identity.repository.AppUserRoleRepository;
import com.jiuze.repair.identity.repository.GrantedPermission;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Component
public class DatabaseJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AppUserRepository users;
    private final AuthSessionRepository sessions;
    private final AppUserRoleRepository userRoles;
    private final AppRolePermissionRepository grants;

    public DatabaseJwtAuthenticationConverter(
            AppUserRepository users,
            AuthSessionRepository sessions,
            AppUserRoleRepository userRoles,
            AppRolePermissionRepository grants) {
        this.users = users;
        this.sessions = sessions;
        this.userRoles = userRoles;
        this.grants = grants;
    }

    @Override
    @Transactional(readOnly = true)
    public AbstractAuthenticationToken convert(Jwt jwt) {
        try {
            UUID userId = UUID.fromString(jwt.getSubject());
            UUID sessionId = UUID.fromString(jwt.getClaimAsString("sid"));
            AppUser user = users.findById(userId).orElseThrow();
            AuthSession session = sessions.findById(sessionId).orElseThrow();
            if (!user.isEnabled() || !session.getUserId().equals(userId) || !session.isActiveAt(OffsetDateTime.now())) {
                throw invalid();
            }
            List<String> roles = userRoles.findEnabledRoleCodesByUserId(userId);
            Map<String, DataScope> permissions = mergePermissions(grants.findCurrentGrantsByUserId(userId));
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
            permissions.keySet().forEach(code -> authorities.add(new SimpleGrantedAuthority(code)));
            CurrentUserPrincipal principal = new CurrentUserPrincipal(
                    userId,
                    sessionId,
                    user.getUsername(),
                    user.getDisplayName(),
                    user.isMustChangePassword(),
                    List.copyOf(roles),
                    Map.copyOf(permissions));
            return new JwtAuthenticationToken(jwt, authorities, user.getUsername()) {
                @Override
                public Object getPrincipal() {
                    return principal;
                }
            };
        } catch (OAuth2AuthenticationException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid();
        }
    }

    private static Map<String, DataScope> mergePermissions(List<GrantedPermission> grants) {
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

    private static OAuth2AuthenticationException invalid() {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_token", "Token 会话无效", null));
    }
}
