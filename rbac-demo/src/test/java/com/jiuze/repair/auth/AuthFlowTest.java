package com.jiuze.repair.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:auth_flow;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "app.auth.max-login-failures-per-user=5",
            "app.auth.max-login-failures-per-source=20"
        })
@AutoConfigureMockMvc
@Transactional
class AuthFlowTest extends AuthIntegrationTestSupport {

    private static final String ORIGINAL_PASSWORD = "Initial!Pass123";

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired AppPermissionRepository permissions;
    @Autowired AppUserRoleRepository userRoles;
    @Autowired AppRolePermissionRepository grants;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder jwtEncoder;

    @BeforeEach
    void createUserAndGrant() {
        AppUser user =
                users.save(new AppUser("admin.test", "测试管理员", passwords.encode(ORIGINAL_PASSWORD)));
        AppRole role = roles.save(new AppRole("ADMIN_TEST", "测试管理员"));
        AppPermission permission =
                permissions.save(new AppPermission(UUID.randomUUID(), "order:read", "查看工单", true));
        userRoles.save(new AppUserRole(user.getId(), role.getId()));
        grants.save(new AppRolePermission(role.getId(), permission.getId(), DataScope.ALL));
    }

    @Test
    void csrfLoginMeRefreshReuseDetectionAndSessionRevocationWork() throws Exception {
        Csrf csrf = csrf();
        MvcResult login =
                login(csrf, ORIGINAL_PASSWORD)
                        .andExpect(status().isOk())
                        .andExpect(
                                header().string(
                                                "Cache-Control",
                                                org.hamcrest.Matchers.containsString("no-store")))
                        .andExpect(cookie().httpOnly("rbac_demo_refresh", true))
                        .andExpect(cookie().sameSite("rbac_demo_refresh", "Strict"))
                        .andExpect(jsonPath("$.tokenType").value("Bearer"))
                        .andExpect(jsonPath("$.expiresIn").value(900))
                        .andExpect(jsonPath("$.user.username").value("admin.test"))
                        .andExpect(jsonPath("$.user.roles[0]").value("ADMIN_TEST"))
                        .andExpect(jsonPath("$.user.permissions[0].code").value("order:read"))
                        .andReturn();
        String accessToken = json(login, "accessToken");
        Cookie oldRefresh = login.getResponse().getCookie("rbac_demo_refresh");

        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("测试管理员"));

        MvcResult refreshed =
                mvc.perform(
                                post("/api/v1/auth/refresh")
                                        .cookie(csrf.cookie(), oldRefresh)
                                        .header(csrf.header(), csrf.token()))
                        .andExpect(status().isOk())
                        .andReturn();
        String refreshedAccess = json(refreshed, "accessToken");
        Cookie nextRefresh = refreshed.getResponse().getCookie("rbac_demo_refresh");
        assertThat(nextRefresh.getValue()).isNotEqualTo(oldRefresh.getValue());

        mvc.perform(
                        post("/api/v1/auth/refresh")
                                .cookie(csrf.cookie(), oldRefresh)
                                .header(csrf.header(), csrf.token()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + refreshedAccess))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void loginAndLogoutRequireCsrfAndLogoutIsIdempotent() throws Exception {
        mvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"username\":\"admin.test\",\"password\":\""
                                                + ORIGINAL_PASSWORD
                                                + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        Csrf csrf = csrf();
        MvcResult login = login(csrf, ORIGINAL_PASSWORD).andExpect(status().isOk()).andReturn();
        String accessToken = json(login, "accessToken");
        Cookie refresh = login.getResponse().getCookie("rbac_demo_refresh");

        mvc.perform(
                        post("/api/v1/auth/logout")
                                .cookie(csrf.cookie(), refresh)
                                .header(csrf.header(), csrf.token()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("rbac_demo_refresh", 0));
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        post("/api/v1/auth/logout")
                                .cookie(csrf.cookie())
                                .header(csrf.header(), csrf.token()))
                .andExpect(status().isNoContent());
    }

    @Test
    void passwordChangeRevokesSessionsAndAllowsNewPassword() throws Exception {
        Csrf csrf = csrf();
        MvcResult login = login(csrf, ORIGINAL_PASSWORD).andExpect(status().isOk()).andReturn();
        String accessToken = json(login, "accessToken");

        mvc.perform(
                        post("/api/v1/auth/change-password")
                                .header("Authorization", "Bearer " + accessToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"currentPassword\":\""
                                                + ORIGINAL_PASSWORD
                                                + "\",\"newPassword\":\"Changed!Pass456\"}"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("rbac_demo_refresh", 0));
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
        login(csrf, ORIGINAL_PASSWORD).andExpect(status().isUnauthorized());
        login(csrf, "Changed!Pass456")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));
    }

    @Test
    void invalidJwtVariantsAndAnonymousMeAreRejected() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        assertRejected(
                issueJwt(
                        "wrong-issuer",
                        List.of("rbac-demo-client"),
                        Instant.now().plusSeconds(300),
                        UUID.randomUUID(),
                        UUID.randomUUID()));
        assertRejected(
                issueJwt(
                        "rbac-demo",
                        List.of("wrong-audience"),
                        Instant.now().plusSeconds(300),
                        UUID.randomUUID(),
                        UUID.randomUUID()));
        assertRejected(
                issueJwt(
                        "rbac-demo",
                        List.of("rbac-demo-client"),
                        Instant.now().minusSeconds(30),
                        UUID.randomUUID(),
                        UUID.randomUUID()));
        assertRejected(
                issueJwt(
                        "rbac-demo",
                        List.of("rbac-demo-client"),
                        Instant.now().plusSeconds(300),
                        UUID.randomUUID(),
                        UUID.randomUUID()));
    }

    @Test
    void repeatedBadPasswordIsRateLimitedWithoutRevealingAccountExistence() throws Exception {
        Csrf csrf = csrf();
        for (int index = 0; index < 5; index++) {
            login(csrf, "wrong-password")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        login(csrf, "wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"));
    }

    private Csrf csrf() throws Exception {
        MvcResult result =
                mvc.perform(get("/api/v1/auth/csrf"))
                        .andExpect(status().isOk())
                        .andExpect(
                                header().string(
                                                "Cache-Control",
                                                org.hamcrest.Matchers.containsString("no-store")))
                        .andExpect(cookie().httpOnly("rbac_demo_csrf", true))
                        .andReturn();
        return new Csrf(
                result.getResponse().getCookie("rbac_demo_csrf"),
                json(result, "headerName"),
                json(result, "token"));
    }

    private org.springframework.test.web.servlet.ResultActions login(Csrf csrf, String password)
            throws Exception {
        return mvc.perform(
                post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header(csrf.header(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"username\":\" ADMIN.TEST \",\"password\":\""
                                        + password
                                        + "\"}"));
    }

    private String json(MvcResult result, String field) throws Exception {
        return new tools.jackson.databind.ObjectMapper()
                .readTree(result.getResponse().getContentAsString())
                .get(field)
                .asString();
    }

    private String issueJwt(
            String issuer, List<String> audience, Instant expiresAt, UUID userId, UUID sessionId) {
        Instant now = Instant.now();
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(issuer)
                        .audience(audience)
                        .subject(userId.toString())
                        .issuedAt(now.minusSeconds(60))
                        .notBefore(now.minusSeconds(60))
                        .expiresAt(expiresAt)
                        .id(UUID.randomUUID().toString())
                        .claim("sid", sessionId.toString())
                        .build();
        return jwtEncoder
                .encode(
                        JwtEncoderParameters.from(
                                JwsHeader.with(SignatureAlgorithm.RS256).type("JWT").build(),
                                claims))
                .getTokenValue();
    }

    private void assertRejected(String token) throws Exception {
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    private record Csrf(Cookie cookie, String header, String token) {}
}
