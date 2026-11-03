package com.jiuze.repair.auth.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final SecurityProblemWriter problems;

    public RestAccessDeniedHandler(SecurityProblemWriter problems) {
        this.problems = problems;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception)
            throws IOException, ServletException {
        boolean csrf = exception instanceof CsrfException;
        problems.write(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                csrf ? "CSRF 校验失败" : "无权执行该操作",
                csrf ? "CSRF_INVALID" : "ACCESS_DENIED");
    }
}
