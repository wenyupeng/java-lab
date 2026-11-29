package com.jiuze.repair.identity.api;

import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.identity.service.IdentityManagementService;
import com.jiuze.repair.repair.api.PagedResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserManagementController {
    private final IdentityManagementService service;

    public UserManagementController(IdentityManagementService service) {
        this.service = service;
    }

    /**
     * Query all users
     */
    @GetMapping
    PagedResponse<UserView> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.users(principal, keyword, enabled, page, size);
    }

    /**
     * Query user by id
     */
    @GetMapping("/{id}")
    UserView get(@PathVariable UUID id, @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.user(principal, id);
    }

    /**
     * create user
     */
    @PostMapping
    ResponseEntity<UserView> create(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        UserView created = service.createUser(principal, request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id())).body(created);
    }

    /**
     * update user
     */
    @PatchMapping("/{id}")
    UserView update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.updateUser(principal, id, request);
    }

    /**
     * update user role
     */
    @PutMapping("/{id}/roles")
    UserView setRoles(
            @PathVariable UUID id,
            @Valid @RequestBody SetUserRolesRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.setUserRoles(principal, id, request);
    }

    /**
     * update password
     */
    @PostMapping("/{id}/reset-password")
    UserView resetPassword(
            @PathVariable UUID id,
            @Valid @RequestBody ResetPasswordRequest request,
            @AuthenticationPrincipal CurrentUserPrincipal principal) {
        return service.resetPassword(principal, id, request);
    }
}
