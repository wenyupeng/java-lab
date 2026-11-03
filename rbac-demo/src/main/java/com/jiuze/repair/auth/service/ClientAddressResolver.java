package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ClientAddressResolver {

    private final Set<String> trustedProxies;

    public ClientAddressResolver(AuthProperties properties) {
        List<String> configured = properties.trustedProxyAddresses();
        this.trustedProxies =
                configured == null
                        ? Set.of()
                        : new HashSet<>(
                                configured.stream()
                                        .filter(value -> value != null && !value.isBlank())
                                        .map(String::strip)
                                        .toList());
    }

    /**
     * identify the real client IP address of an incoming HTTP request
     * @param request request
     * @return IP addr
     */
    public String resolve(HttpServletRequest request) {
        String remoteAddress = canonical(request.getRemoteAddr());
        if (!trustedProxies.contains(remoteAddress)) return remoteAddress;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) return remoteAddress;
        String candidate = forwarded.split(",", 2)[0].strip();
        return canonical(candidate);
    }

    /**
     * Canonicalize the host address for IPv6
     * @param value ipAddr
     * @return Canonical ip
     */
    private static String canonical(String value) {
        if (value == null
                || value.isBlank()
                || value.length() > 64
                || !value.matches("[0-9A-Fa-f:.]+")) return "unknown";
        try {
            return InetAddress.getByName(value).getHostAddress();
        } catch (Exception exception) {
            return "unknown";
        }
    }
}
