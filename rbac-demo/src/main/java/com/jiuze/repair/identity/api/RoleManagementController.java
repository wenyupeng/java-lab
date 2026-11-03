package com.jiuze.repair.identity.api;

import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.identity.service.IdentityManagementService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RoleManagementController {
    private final IdentityManagementService service;

    public RoleManagementController(IdentityManagementService service) {
        this.service = service;
    }

    @GetMapping("/permissions")
    List<PermissionCatalogView> permissions(
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.permissions(principal);
    }

    @GetMapping("/roles")
    List<RoleView> roles(@AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.roles(principal);
    }

    @GetMapping("/roles/{id}")
    RoleView role(@PathVariable UUID id, @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.role(principal, id);
    }

    @PostMapping("/roles")
    ResponseEntity<RoleView> create(
            @Valid @RequestBody CreateRoleRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        RoleView created = service.createRole(principal, request);
        return ResponseEntity.created(URI.create("/api/v1/roles/" + created.id())).body(created);
    }

    @PatchMapping("/roles/{id}")
    RoleView update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRoleRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.updateRole(principal, id, request);
    }

    @PutMapping("/roles/{id}/permissions")
    RoleView setPermissions(
            @PathVariable UUID id,
            @Valid @RequestBody SetRolePermissionsRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.setRolePermissions(principal, id, request);
    }
}
