package com.jiuze.repair.identity.api;

import jakarta.validation.constraints.NotBlank;

public record ResetPasswordRequest(@NotBlank String temporaryPassword, long version) {}
