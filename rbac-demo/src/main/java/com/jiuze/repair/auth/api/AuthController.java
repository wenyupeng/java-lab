package com.jiuze.repair.auth.api;

import com.jiuze.repair.auth.config.AuthProperties;
import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.auth.service.AuthResult;
import com.jiuze.repair.auth.service.AuthService;
import com.jiuze.repair.auth.service.ClientAddressResolver;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    public static final String REFRESH_COOKIE = "rbac_demo_refresh";

    private final AuthService auth;
    private final AuthProperties properties;
    private final ClientAddressResolver clientAddresses;

    public AuthController(AuthService auth, AuthProperties properties, ClientAddressResolver clientAddresses) {
        this.auth = auth;
        this.properties = properties;
        this.clientAddresses = clientAddresses;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthResult result) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshCookie(result.refreshToken(), properties.sessionTtl().toSeconds())
                                .toString())
                .cacheControl(CacheControl.noStore())
                .body(result.response());
    }

    private ResponseCookie refreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.refreshCookieSecure())
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(maxAgeSeconds)
                .build();
    }

    @GetMapping("/csrf")
    ResponseEntity<CsrfResponse> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        return noStore(new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken()));
    }

    /**
     * user login
     *
     * @param request     username & password
     * @param httpRequest request
     * @return authEntity
     */
    @PostMapping("/login")
    ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        AuthResult result = auth.login(request, clientAddresses.resolve(httpRequest));
        return withRefreshCookie(result);
    }

    /**
     * refresh token
     *
     * @param refreshToken refreshToken
     * @return authEntity
     */
    @PostMapping("/refresh")
    ResponseEntity<AuthResponse> refresh(@Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE, required = false)
                                         String refreshToken) {
        return withRefreshCookie(auth.refresh(refreshToken));
    }

    /**
     * user logout
     *
     * @param refreshToken refreshToken
     * @return void
     */
    @PostMapping("/logout")
    @ApiResponse(responseCode = "204", description = "已退出登录并清除刷新 Cookie")
    ResponseEntity<Void> logout(@Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE, required = false)
                                String refreshToken) {
        auth.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", 0).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }

    /**
     * get user info
     *
     * @param principal user info
     * @return view of user data
     */
    @GetMapping("/me")
    ResponseEntity<CurrentUserView> me(@AuthenticationPrincipal CurrentUserPrincipal principal) {
        return noStore(auth.me(principal));
    }

    @PostMapping("/change-password")
    @ApiResponse(responseCode = "204", description = "密码已修改，请重新登录")
    ResponseEntity<Void> changePassword(@AuthenticationPrincipal CurrentUserPrincipal principal,
                                        @Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(principal, request);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", 0).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
