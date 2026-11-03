package com.jiuze.repair.lab;

import com.jiuze.repair.auth.security.AuthorizationService;
import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.identity.domain.DataScope;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only teaching endpoint. A permission grant is not authorization for a particular order:
 * ASSIGNED still requires the business module to check the resource owner/participants.
 */
@RestController
public class PermissionProbeController {
    private final AuthorizationService authorization;

    public PermissionProbeController(AuthorizationService authorization) {
        this.authorization = authorization;
    }

    @GetMapping("/api/v1/lab/check")
    public ResponseEntity<PermissionDecision> check(
            @AuthenticationPrincipal CurrentUserPrincipal principal,
            @RequestParam String permission) {
        DataScope scope = authorization.require(principal, permission);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new PermissionDecision(principal.id(), permission, scope));
    }

    public record PermissionDecision(UUID userId, String permission, DataScope dataScope) {}
}
