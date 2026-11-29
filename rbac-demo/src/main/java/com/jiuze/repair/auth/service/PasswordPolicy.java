package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.api.AuthException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {

    public void validate(String password) {
        if (password == null || password.length() < 12) {
            throw new AuthException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "WEAK_PASSWORD",
                    "密码至少需要 12 个字符");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AuthException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "PASSWORD_TOO_LONG",
                    "密码的 UTF-8 长度不能超过 72 字节");
        }

        if (!password.matches(".*[A-Za-z].*")
                || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new AuthException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "WEAK_PASSWORD",
                    "密码必须包含字母、数字和特殊字符");
        }
    }
}
