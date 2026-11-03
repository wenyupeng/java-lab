package com.jiuze.repair.lab;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jiuze.repair.auth.AuthIntegrationTestSupport;
import com.jiuze.repair.auth.api.LoginRequest;
import com.jiuze.repair.auth.service.AuthService;
import com.jiuze.repair.identity.domain.*;
import com.jiuze.repair.identity.repository.*;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Exercises real database grants and signed JWTs; no mocked SecurityContext. */
@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:permission_probe;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@AutoConfigureMockMvc
@Transactional
class PermissionProbeTest extends AuthIntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired PasswordEncoder encoder;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired AppPermissionRepository permissions;
    @Autowired AppUserRoleRepository userRoles;
    @Autowired AppRolePermissionRepository grants;
    AppUser user;
    AppRole role;
    AppPermission read;
    String token;

    @BeforeEach
    void seed() {
        user = new AppUser("lab.technician", "维修员 A", encoder.encode("Testing!Pass123"));
        user.changePasswordHash(user.getPasswordHash(), false);
        user = users.save(user);
        role = roles.save(new AppRole("LAB_TECHNICIAN", "维修员"));
        read = permissions.save(new AppPermission(UUID.randomUUID(), "order:read", "查看工单", true));
        userRoles.save(new AppUserRole(user.getId(), role.getId()));
        grants.save(new AppRolePermission(role.getId(), read.getId(), DataScope.ASSIGNED));
        token =
                "Bearer "
                        + auth.login(new LoginRequest("lab.technician", "Testing!Pass123"), "lab")
                                .response()
                                .accessToken();
    }

    @Test
    void anonymousCannotCheckPermissions() throws Exception {
        mvc.perform(get("/api/v1/lab/check").param("permission", "order:read"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void assignedGrantIsReturnedWithoutClaimingAccessToAnySpecificOrder() throws Exception {
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permission").value("order:read"))
                .andExpect(jsonPath("$.dataScope").value("ASSIGNED"))
                .andExpect(jsonPath("$.userId").value(user.getId().toString()));
    }

    @Test
    void absentPermissionIsForbidden() throws Exception {
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "role:manage")
                                .header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
    }

    @Test
    void broaderGrantWinsAcrossRolesOnTheNextRequestWithSameToken() throws Exception {
        AppRole second = roles.save(new AppRole("LAB_SUPERVISOR", "主管"));
        userRoles.save(new AppUserRole(user.getId(), second.getId()));
        grants.save(new AppRolePermission(second.getId(), read.getId(), DataScope.ALL));
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataScope").value("ALL"));
    }

    @Test
    void disablingRoleRemovesPermissionOnNextRequest() throws Exception {
        role.update(role.getName(), false);
        roles.saveAndFlush(role);
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void disablingUserInvalidatesToken() throws Exception {
        user.updateProfile(user.getDisplayName(), false);
        users.saveAndFlush(user);
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeRequiredBlocksGrantedPermission() throws Exception {
        user.changePasswordHash(user.getPasswordHash(), true);
        users.saveAndFlush(user);
        mvc.perform(
                        get("/api/v1/lab/check")
                                .param("permission", "order:read")
                                .header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }
}
