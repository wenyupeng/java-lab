package com.jiuze.repair.auth.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        String issuer,
        String audience,
        Duration accessTokenTtl,
        Duration sessionTtl,
        String privateKey,
        String publicKey,
        boolean refreshCookieSecure,
        List<String> trustedProxyAddresses,
        Duration loginWindow,
        int maxLoginFailuresPerUser,
        int maxLoginFailuresPerSource,
        BootstrapAdmin bootstrapAdmin) {

    public record BootstrapAdmin(String username, String displayName, String password) {}
}
