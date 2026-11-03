package com.jiuze.repair.auth.api;

import org.springframework.http.HttpStatus;

public class AuthException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public AuthException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static AuthException unauthorized() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误");
    }

    public static AuthException invalidToken() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "登录状态无效或已过期");
    }

    public static AuthException feishuFailure(String message) {
        return new AuthException(HttpStatus.UNAUTHORIZED, "FEISHU_AUTH_FAILED", message);
    }

    public static AuthException feishuUnavailable() {
        return new AuthException(
                HttpStatus.SERVICE_UNAVAILABLE, "FEISHU_UNAVAILABLE", "飞书登录服务暂时不可用");
    }

    public static AuthException forbidden(String code, String message) {
        return new AuthException(HttpStatus.FORBIDDEN, code, message);
    }
}
