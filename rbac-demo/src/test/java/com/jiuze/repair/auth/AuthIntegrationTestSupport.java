package com.jiuze.repair.auth;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

public abstract class AuthIntegrationTestSupport {

    private static final KeyPair KEY_PAIR = generateKeyPair();

    @DynamicPropertySource
    static void authProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "app.auth.private-key",
                () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPrivate().getEncoded()));
        registry.add(
                "app.auth.public-key",
                () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception exception) {
            throw new IllegalStateException("无法生成测试 RSA 密钥", exception);
        }
    }
}
