package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.api.AuthResponse;

public record AuthResult(AuthResponse response, String refreshToken) {}
