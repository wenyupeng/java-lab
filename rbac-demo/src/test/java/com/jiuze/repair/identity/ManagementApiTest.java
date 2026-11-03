package com.jiuze.repair.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jiuze.repair.auth.AuthIntegrationTestSupport;
import com.jiuze.repair.auth.api.LoginRequest;
import com.jiuze.repair.auth.service.AuthService;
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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:management_api;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@AutoConfigureMockMvc
@Transactional
class ManagementApiTest extends AuthIntegrationTestSupport {
    private static final String PASSWORD = "Testing!Pass123";
    private static final String RESET_PASSWORD = "Changed!Pass456";

    @Autowired MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();
    @Autowired AuthService auth;
    @Autowired PasswordEncoder encoder;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired AppPermissionRepository permissions;
    @Autowired AppUserRoleRepository userRoles;
    @Autowired AppRolePermissionRepository rolePermissions;

    private AppUser admin;
    private AppRole adminRole;
    private AppRole commercialRole;
    private AppPermission userManage;

    @BeforeEach
    void seed() {
        userManage = permission("user:manage", false);
        AppPermission roleManage = permission("role:manage", false);
        AppPermission auditRead = permission("audit:read", false);
        adminRole = roles.save(AppRole.builtIn("ADMIN", "系统管理员"));
        commercialRole = roles.save(AppRole.builtIn("COMMERCIAL", "业务员工"));
        grant(adminRole, userManage, DataScope.ALL);
        grant(adminRole, roleManage, DataScope.ALL);
        grant(adminRole, auditRead, DataScope.ALL);
        admin = user("admin.management", "管理员", adminRole);
        user("plain.commercial", "普通员工", commercialRole);
    }

    @Test
    void userSearchFiltersStatusBeforePagingAndListsEnabledUsersFirst() throws Exception {
        user("status.first", "状态测试一", commercialRole);
        user("status.second", "状态测试二", commercialRole);
        var disabled = user("status.disabled", "状态测试禁用", commercialRole);
        disabled.updateProfile(disabled.getDisplayName(), false);
        users.saveAndFlush(disabled);
        String token = bearer("admin.management", "status-search");

        mvc.perform(
                        get("/api/v1/users")
                                .header("Authorization", token)
                                .param("keyword", "status.")
                                .param("enabled", "true")
                                .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].enabled").value(true));
        mvc.perform(
                        get("/api/v1/users")
                                .header("Authorization", token)
                                .param("keyword", "状态测试")
                                .param("enabled", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].username").value("status.disabled"));
        mvc.perform(
                        get("/api/v1/users")
                                .header("Authorization", token)
                                .param("keyword", "status.")
                                .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].enabled").value(true))
                .andExpect(jsonPath("$.content[1].enabled").value(true))
                .andExpect(jsonPath("$.content[2].enabled").value(false));
    }

    @Test
    void displayNameCanBeEditedWithoutChangingUsernameStatusOrRoles() throws Exception {
        var target = user("rename.target", "原显示名称", commercialRole);
        target.updateProfile(target.getDisplayName(), false);
        target = users.saveAndFlush(target);
        String token = bearer("admin.management", "rename");
        mvc.perform(
                        patch("/api/v1/users/{id}", target.getId())
                                .header("Authorization", token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"displayName":"  修改后的名称  ","enabled":false,"version":%d}
                                """
                                                .formatted(target.getVersion())))
                .andExpect(status().isOk());
        users.flush();
        mvc.perform(get("/api/v1/users/{id}", target.getId()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("修改后的名称"))
                .andExpect(jsonPath("$.username").value("rename.target"))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.roles[0]").value("COMMERCIAL"));
    }

    @Test
    void managementRequiresDedicatedPermission() throws Exception {
        mvc.perform(
                        get("/api/v1/users")
                                .header("Authorization", bearer("plain.commercial", "plain")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
    }

    @Test
    void adminCanCreateUserAndReadAuditTrail() throws Exception {
        mvc.perform(
                        post("/api/v1/users")
                                .header("Authorization", bearer("admin.management", "create"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"username":"new.user","displayName":"新用户",
                                 "temporaryPassword":"Testing!Pass123","roleIds":["%s"]}
                                """
                                                .formatted(commercialRole.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("new.user"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.roles[0]").value("COMMERCIAL"));

        mvc.perform(
                        get("/api/v1/audit-events")
                                .header("Authorization", bearer("admin.management", "audit"))
                                .param("action", "USER_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].targetType").value("USER"));
    }

    @Test
    void passwordResetRevokesAllExistingSessions() throws Exception {
        AppUser target = users.findByUsername("plain.commercial").orElseThrow();
        String targetToken = bearer("plain.commercial", "target-before-reset");

        mvc.perform(
                        post("/api/v1/users/{id}/reset-password", target.getId())
                                .header("Authorization", bearer("admin.management", "reset"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"temporaryPassword":"%s","version":%d}
                                """
                                                .formatted(RESET_PASSWORD, target.getVersion())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mvc.perform(get("/api/v1/auth/me").header("Authorization", targetToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lastEnabledAdministratorCannotBeDisabledOrDemoted() throws Exception {
        String adminToken = bearer("admin.management", "last-admin");
        mvc.perform(
                        patch("/api/v1/users/{id}", admin.getId())
                                .header("Authorization", adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"displayName":"管理员","enabled":false,"version":%d}
                                """
                                                .formatted(admin.getVersion())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("系统必须至少保留一个启用的管理员账户"));

        mvc.perform(
                        put("/api/v1/users/{id}/roles", admin.getId())
                                .header("Authorization", adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"roleIds":["%s"],"version":%d}
                                """
                                                .formatted(
                                                        commercialRole.getId(),
                                                        admin.getVersion())))
                .andExpect(status().isConflict());
    }

    @Test
    void assignedScopeIsRejectedForPermissionThatDoesNotSupportIt() throws Exception {
        String response =
                mvc.perform(
                                post("/api/v1/roles")
                                        .header(
                                                "Authorization",
                                                bearer("admin.management", "role-create"))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"code\":\"CUSTOM\",\"name\":\"自定义角色\"}"))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        JsonNode created = json.readTree(response);

        mvc.perform(
                        put("/api/v1/roles/{id}/permissions", created.get("id").asString())
                                .header("Authorization", bearer("admin.management", "grant"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"permissions":[{"permissionId":"%s","dataScope":"ASSIGNED"}],"version":%d}
                                """
                                                .formatted(
                                                        userManage.getId(),
                                                        created.get("version").asLong())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    private AppPermission permission(String code, boolean assigned) {
        return permissions.save(new AppPermission(UUID.randomUUID(), code, code, assigned));
    }

    @Test
    void firstVisitorGrantCanRefreshButLaterRoleChangesRevokeSession() throws Exception {
        AppRole visitorRole = roles.save(AppRole.builtIn("VISITOR", "访客"));
        AppUser visitor = user("new.visitor", "新访客", visitorRole);
        grant(commercialRole, permission("order:read", true), DataScope.ALL);
        var visitorSession = auth.login(new LoginRequest("new.visitor", PASSWORD), "visitor");
        String adminToken = bearer("admin.management", "onboarding");
        String updated =
                mvc.perform(
                                put("/api/v1/users/{id}/roles", visitor.getId())
                                        .header("Authorization", adminToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"roleIds\":[\"%s\"],\"version\":%d}"
                                                        .formatted(
                                                                commercialRole.getId(),
                                                                visitor.getVersion())))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        var refreshed = auth.refresh(visitorSession.refreshToken());
        assertThat(refreshed.response().user().roles()).containsExactly("COMMERCIAL");
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header(
                                        "Authorization",
                                        "Bearer " + refreshed.response().accessToken()))
                .andExpect(status().isOk());

        mvc.perform(
                        put("/api/v1/users/{id}/roles", visitor.getId())
                                .header("Authorization", adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"roleIds\":[\"%s\"],\"version\":%d}"
                                                .formatted(
                                                        visitorRole.getId(),
                                                        json.readTree(updated)
                                                                .get("version")
                                                                .asLong())))
                .andExpect(status().isOk());
        assertThatThrownBy(() -> auth.refresh(refreshed.refreshToken()))
                .isInstanceOf(com.jiuze.repair.auth.api.AuthException.class);
    }

    @Test
    void visitorWithExistingBusinessAccessStillLosesSessionOnRoleChange() throws Exception {
        AppRole visitorRole = roles.save(AppRole.builtIn("VISITOR", "访客"));
        grant(visitorRole, permission("order:read", true), DataScope.ALL);
        AppUser visitor = user("active.visitor", "已授权访客", visitorRole);
        var session = auth.login(new LoginRequest("active.visitor", PASSWORD), "active-visitor");
        mvc.perform(
                        put("/api/v1/users/{id}/roles", visitor.getId())
                                .header("Authorization", bearer("admin.management", "change-role"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"roleIds\":[\"%s\"],\"version\":%d}"
                                                .formatted(
                                                        commercialRole.getId(),
                                                        visitor.getVersion())))
                .andExpect(status().isOk());
        assertThatThrownBy(() -> auth.refresh(session.refreshToken()))
                .isInstanceOf(com.jiuze.repair.auth.api.AuthException.class);
    }

    private void grant(AppRole role, AppPermission permission, DataScope scope) {
        rolePermissions.save(new AppRolePermission(role.getId(), permission.getId(), scope));
    }

    private AppUser user(String username, String displayName, AppRole role) {
        AppUser user = new AppUser(username, displayName, encoder.encode(PASSWORD));
        user.changePasswordHash(user.getPasswordHash(), false);
        users.save(user);
        userRoles.save(new AppUserRole(user.getId(), role.getId()));
        return user;
    }

    private String bearer(String username, String source) {
        return "Bearer "
                + auth.login(new LoginRequest(username, PASSWORD), source).response().accessToken();
    }
}
