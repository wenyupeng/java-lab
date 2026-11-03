package com.jiuze.repair.auth.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
public class SecurityProblemWriter {

    public void write(HttpServletResponse response, int status, String title, String code)
            throws IOException {
        String requestId = safe(MDC.get("requestId"));
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter()
                .write(
                        "{\"title\":\""
                                + safe(title)
                                + "\",\"status\":"
                                + status
                                + ",\"code\":\""
                                + safe(code)
                                + "\",\"requestId\":\""
                                + requestId
                                + "\"}");
    }

    private static String safe(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "");
    }
}
