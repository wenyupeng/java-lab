package com.jiuze.repair.identity.service;

import com.jiuze.repair.audit.domain.AuditEvent;
import com.jiuze.repair.audit.domain.AuditOutcome;
import com.jiuze.repair.audit.repository.AuditEventRepository;
import com.jiuze.repair.auth.api.AuthException;
import com.jiuze.repair.auth.repository.AuthSessionRepository;
import com.jiuze.repair.auth.security.AuthorizationService;
import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.auth.service.PasswordPolicy;
import com.jiuze.repair.common.web.ResourceNotFoundException;
import com.jiuze.repair.identity.api.CreateRoleRequest;
import com.jiuze.repair.identity.api.CreateUserRequest;
import com.jiuze.repair.identity.api.PermissionCatalogView;
import com.jiuze.repair.identity.api.ResetPasswordRequest;
import com.jiuze.repair.identity.api.RoleGrantView;
import com.jiuze.repair.identity.api.RoleView;
import com.jiuze.repair.identity.api.SetRolePermissionsRequest;
import com.jiuze.repair.identity.api.SetUserRolesRequest;
import com.jiuze.repair.identity.api.UpdateRoleRequest;
import com.jiuze.repair.identity.api.UpdateUserRequest;
import com.jiuze.repair.identity.api.UserView;
import com.jiuze.repair.identity.domain.AppPermission;
import com.jiuze.repair.identity.domain.AppRole;
import com.jiuze.repair.identity.domain.AppRolePermission;
import com.jiuze.repair.identity.domain.AppUser;
import com.jiuze.repair.identity.domain.AppUserRole;
import com.jiuze.repair.identity.domain.DataScope;
import com.jiuze.repair.identity.repository.AppPermissionRepository;
import com.jiuze.repair.identity.repository.AppRolePermissionRepository;
import com.jiuze.repair.identity.repository.AppRoleRepository;
import com.jiuze.repair.identity.repository.AppUserRepository;
import com.jiuze.repair.identity.repository.AppUserRoleRepository;
import com.jiuze.repair.repair.api.PagedResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class IdentityManagementService {

    private final AppUserRepository users;
    private final AppRoleRepository roles;
    private final AppPermissionRepository permissions;
    private final AppUserRoleRepository userRoles;
    private final AppRolePermissionRepository rolePermissions;
    private final AuthSessionRepository sessions;
    private final AuditEventRepository audits;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthorizationService authorization;

    public IdentityManagementService(
            AppUserRepository users,
            AppRoleRepository roles,
            AppPermissionRepository permissions,
            AppUserRoleRepository userRoles,
            AppRolePermissionRepository rolePermissions,
            AuthSessionRepository sessions,
            AuditEventRepository audits,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            AuthorizationService authorization) {
        this.users = users;
        this.roles = roles;
        this.permissions = permissions;
        this.userRoles = userRoles;
        this.rolePermissions = rolePermissions;
        this.sessions = sessions;
        this.audits = audits;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.authorization = authorization;
    }

    public PagedResponse<UserView> users(
            CurrentUserPrincipal principal, String keyword, Boolean enabled, int page, int size) {
        authorization.require(principal, "user:manage");
        String normalized = keyword == null || keyword.isBlank() ? "" : keyword.trim();
        return PagedResponse.from(
                users.search(
                                normalized,
                                enabled,
                                PageRequest.of(
                                        Math.max(page, 0),
                                        Math.min(Math.max(size, 1), 100),
                                        Sort.by(
                                                Sort.Order.desc("enabled"),
                                                Sort.Order.desc("updatedAt"),
                                                Sort.Order.asc("id"))))
                        .map(this::toUser));
    }

    public UserView user(CurrentUserPrincipal principal, UUID id) {
        authorization.require(principal, "user:manage");
        return toUser(findUser(id));
    }

    @Transactional
    public UserView createUser(CurrentUserPrincipal principal, CreateUserRequest request) {
        authorization.require(principal, "user:manage");

        passwordPolicy.validate(request.temporaryPassword());
        String username = request.username().strip().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) throw conflict("用户名已存在");
        List<AppRole> selectedRoles = requireEnabledRoles(request.roleIds());
        AppUser user =
                users.save(
                        new AppUser(
                                username,
                                request.displayName().trim(),
                                passwordEncoder.encode(request.temporaryPassword())));
        selectedRoles.forEach(role -> userRoles.save(new AppUserRole(user.getId(), role.getId())));
        audit(principal, "USER_CREATED", "USER", user.getId(), "创建用户 " + username);
        return toUser(user);
    }

    @Transactional
    public UserView updateUser(CurrentUserPrincipal principal, UUID id, UpdateUserRequest request) {
        authorization.require(principal, "user:manage");
        AppUser user = users.findByIdForUpdate(id).orElseThrow(() -> userNotFound(id));
        requireVersion(user.getVersion(), request.version(), "用户");
        if (user.isEnabled() && !request.enabled() && hasRole(user.getId(), "ADMIN")) {
            requireAnotherEnabledAdmin();
        }
        boolean disabled = user.isEnabled() && !request.enabled();
        user.updateProfile(request.displayName().trim(), request.enabled());
        if (disabled) revokeSessions(user.getId(), "USER_DISABLED_BY_ADMIN");
        audit(
                principal,
                "USER_UPDATED",
                "USER",
                user.getId(),
                request.enabled() ? "更新用户资料" : "禁用用户");
        return toUser(user);
    }

    @Transactional
    public UserView setUserRoles(
            CurrentUserPrincipal principal, UUID id, SetUserRolesRequest request) {
        authorization.require(principal, "user:manage");
        AppUser user = users.findByIdForUpdate(id).orElseThrow(() -> userNotFound(id));
        requireVersion(user.getVersion(), request.version(), "用户");
        List<AppRole> selectedRoles = requireEnabledRoles(request.roleIds());
        boolean hadAdmin = hasRole(user.getId(), "ADMIN");
        boolean keepsAdmin =
                selectedRoles.stream().anyMatch(role -> "ADMIN".equals(role.getCode()));
        if (user.isEnabled() && hadAdmin && !keepsAdmin) requireAnotherEnabledAdmin();
        // Initial onboarding may continue in the already verified visitor session.
        // All other role changes retain the existing forced reauthentication policy.
        boolean pendingVisitor =
                user.isEnabled()
                        && userRoles.findByIdUserId(id).size() == 1
                        && userRoles.findEnabledRoleCodesByUserId(id).equals(List.of("VISITOR"))
                        && rolePermissions.findCurrentGrantsByUserId(id).isEmpty();
        user.touch();

        userRoles.deleteByIdUserId(user.getId());
        selectedRoles.forEach(role -> userRoles.save(new AppUserRole(user.getId(), role.getId())));

        if (!pendingVisitor) revokeSessions(user.getId(), "ROLES_CHANGED");
        audit(
                principal,
                "USER_ROLES_CHANGED",
                "USER",
                user.getId(),
                "角色设为 " + selectedRoles.stream().map(AppRole::getCode).sorted().toList());
        return toUser(user);
    }

    @Transactional
    public UserView resetPassword(
            CurrentUserPrincipal principal, UUID id, ResetPasswordRequest request) {
        authorization.require(principal, "user:manage");

        passwordPolicy.validate(request.temporaryPassword());
        AppUser user = users.findByIdForUpdate(id).orElseThrow(() -> userNotFound(id));
        requireVersion(user.getVersion(), request.version(), "用户");
        user.changePasswordHash(passwordEncoder.encode(request.temporaryPassword()), true);

        revokeSessions(user.getId(), "PASSWORD_RESET_BY_ADMIN");
        audit(principal, "USER_PASSWORD_RESET", "USER", user.getId(), "管理员重置临时密码");
        return toUser(user);
    }

    public List<PermissionCatalogView> permissions(CurrentUserPrincipal principal) {
        authorization.require(principal, "role:manage");
        return permissions.findAll(Sort.by("code")).stream().map(this::toPermission).toList();
    }

    public List<RoleView> roles(CurrentUserPrincipal principal) {
        authorization.requireAny(principal, "role:manage", "user:manage");
        return roles.findAll(Sort.by("code")).stream().map(this::toRole).toList();
    }

    public RoleView role(CurrentUserPrincipal principal, UUID id) {
        authorization.require(principal, "role:manage");
        return toRole(findRole(id));
    }

    @Transactional
    public RoleView createRole(CurrentUserPrincipal principal, CreateRoleRequest request) {
        authorization.require(principal, "role:manage");
        String code = request.code().strip().toUpperCase(Locale.ROOT);
        if (roles.existsByCode(code)) throw conflict("角色编码已存在");
        AppRole role = roles.save(new AppRole(code, request.name().trim()));
        audit(principal, "ROLE_CREATED", "ROLE", role.getId(), "创建角色 " + code);
        return toRole(role);
    }

    @Transactional
    public RoleView updateRole(CurrentUserPrincipal principal, UUID id, UpdateRoleRequest request) {
        authorization.require(principal, "role:manage");
        AppRole role = findRole(id);
        requireVersion(role.getVersion(), request.version(), "角色");
        if ("ADMIN".equals(role.getCode())
                && (!request.enabled() || !role.getName().equals(request.name().trim()))) {
            throw conflict("内置管理员角色不允许修改");
        }
        role.update(request.name().trim(), request.enabled());
        audit(principal, "ROLE_UPDATED", "ROLE", role.getId(), "更新角色 " + role.getCode());
        return toRole(role);
    }

    @Transactional
    public RoleView setRolePermissions(
            CurrentUserPrincipal principal, UUID id, SetRolePermissionsRequest request) {
        authorization.require(principal, "role:manage");
        AppRole role = findRole(id);
        requireVersion(role.getVersion(), request.version(), "角色");
        if ("ADMIN".equals(role.getCode())) throw conflict("内置管理员角色权限不允许修改");
        Set<UUID> ids =
                request.permissions().stream()
                        .map(SetRolePermissionsRequest.Grant::permissionId)
                        .collect(Collectors.toSet());
        if (ids.size() != request.permissions().size()) throw badRequest("权限不能重复");
        Map<UUID, AppPermission> catalog =
                permissions.findAllById(ids).stream()
                        .collect(Collectors.toMap(AppPermission::getId, Function.identity()));
        if (catalog.size() != ids.size()) throw badRequest("包含不存在的权限");
        for (SetRolePermissionsRequest.Grant grant : request.permissions()) {
            AppPermission permission = catalog.get(grant.permissionId());
            if (grant.dataScope() == DataScope.ASSIGNED && !permission.isSupportsAssigned()) {
                throw badRequest(permission.getCode() + " 不支持 ASSIGNED 数据范围");
            }
        }
        role.touch();
        rolePermissions.deleteByIdRoleId(role.getId());
        request.permissions()
                .forEach(
                        grant ->
                                rolePermissions.save(
                                        new AppRolePermission(
                                                role.getId(),
                                                grant.permissionId(),
                                                grant.dataScope())));
        audit(
                principal,
                "ROLE_PERMISSIONS_CHANGED",
                "ROLE",
                role.getId(),
                "更新角色权限，共 " + request.permissions().size() + " 项");
        return toRole(role);
    }

    private UserView toUser(AppUser user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.isEnabled(),
                user.isMustChangePassword(),
                userRoles.findEnabledRoleCodesByUserId(user.getId()),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                user.getVersion());
    }

    private PermissionCatalogView toPermission(AppPermission permission) {
        return new PermissionCatalogView(
                permission.getId(),
                permission.getCode(),
                permission.getName(),
                permission.isSupportsAssigned());
    }

    private RoleView toRole(AppRole role) {
        Map<UUID, AppPermission> catalog =
                permissions.findAll().stream()
                        .collect(Collectors.toMap(AppPermission::getId, Function.identity()));
        List<RoleGrantView> grants =
                rolePermissions.findByIdRoleId(role.getId()).stream()
                        .map(
                                grant -> {
                                    AppPermission permission =
                                            catalog.get(grant.getId().getPermissionId());
                                    return new RoleGrantView(
                                            permission.getId(),
                                            permission.getCode(),
                                            permission.getName(),
                                            grant.getDataScope());
                                })
                        .sorted(Comparator.comparing(RoleGrantView::permissionCode))
                        .toList();
        return new RoleView(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.isEnabled(),
                role.isBuiltIn(),
                grants,
                role.getCreatedAt(),
                role.getUpdatedAt(),
                role.getVersion());
    }

    private List<AppRole> requireEnabledRoles(Set<UUID> roleIds) {
        if (roleIds == null) throw badRequest("角色集合不能为空");
        List<AppRole> found = roles.findAllById(new HashSet<>(roleIds));
        if (found.size() != roleIds.size() || found.stream().anyMatch(role -> !role.isEnabled())) {
            throw badRequest("包含不存在或已禁用的角色");
        }
        return found;
    }

    private boolean hasRole(UUID userId, String code) {
        return userRoles.findEnabledRoleCodesByUserId(userId).contains(code);
    }

    private void requireAnotherEnabledAdmin() {
        roles.findByCodeForUpdate("ADMIN").orElseThrow(() -> conflict("管理员角色不存在"));
        if (userRoles.countEnabledUsersByRoleCode("ADMIN") <= 1) {
            throw conflict("系统必须至少保留一个启用的管理员账户");
        }
    }

    private void revokeSessions(UUID userId, String reason) {
        sessions.revokeAllByUserId(userId, OffsetDateTime.now(ZoneOffset.UTC), reason);
    }

    private AppUser findUser(UUID id) {
        return users.findById(id).orElseThrow(() -> userNotFound(id));
    }

    private AppRole findRole(UUID id) {
        return roles.findById(id).orElseThrow(() -> new ResourceNotFoundException("未找到角色：" + id));
    }

    private ResourceNotFoundException userNotFound(UUID id) {
        return new ResourceNotFoundException("未找到用户：" + id);
    }

    private void requireVersion(long actual, long expected, String type) {
        if (actual != expected) throw conflict(type + "已被其他用户更新，请刷新后重试");
    }

    private AuthException conflict(String message) {
        return new AuthException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    private AuthException badRequest(String message) {
        return new AuthException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    private void audit(
            CurrentUserPrincipal principal,
            String action,
            String targetType,
            UUID targetId,
            String summary) {
        audits.save(
                new AuditEvent(
                        principal.id(),
                        principal.displayName(),
                        action,
                        targetType,
                        targetId.toString(),
                        AuditOutcome.SUCCESS,
                        org.slf4j.MDC.get("requestId"),
                        summary,
                        OffsetDateTime.now(ZoneOffset.UTC)));
    }
}
