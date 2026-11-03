package com.jiuze.repair.auth.api;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        CurrentUserView user) {}
