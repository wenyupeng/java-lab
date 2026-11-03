package com.jiuze.repair.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Configuration
public class AuthKeyConfiguration {

    @Bean
    JwtEncoder jwtEncoder(AuthProperties properties) {
        RSAPrivateKey privateKey = readPrivateKey(properties.privateKey());
        RSAPublicKey publicKey = readPublicKey(properties.publicKey());
        if (publicKey.getModulus().bitLength() < 2048 || !publicKey.getModulus().equals(privateKey.getModulus())) {
            throw new IllegalStateException("JWT RSA 密钥必须至少 2048 位，且公私钥必须配对");
        }
        return NimbusJwtEncoder.withKeyPair(publicKey, privateKey)
                .algorithm(SignatureAlgorithm.RS256)
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(AuthProperties properties) {
        RSAPublicKey publicKey = readPublicKey(properties.publicKey());
        if (publicKey.getModulus().bitLength() < 2048) {
            throw new IllegalStateException("JWT RSA 公钥必须至少 2048 位");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        OAuth2TokenValidator<Jwt> issuer = JwtValidators.createDefaultWithIssuer(required(properties.issuer(), "issuer"));
        OAuth2TokenValidator<Jwt> audience =
                jwt ->
                        jwt.getAudience().contains(required(properties.audience(), "audience"))
                                ? OAuth2TokenValidatorResult.success()
                                : OAuth2TokenValidatorResult.failure(
                                new OAuth2Error("invalid_token", "JWT audience 无效", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuer, audience));
        return decoder;
    }

    private static RSAPrivateKey readPrivateKey(String configured) {
        try {
            byte[] encoded =
                    Base64.getDecoder()
                            .decode(
                                    stripPem(
                                            required(configured, "private-key"),
                                            "-----BEGIN PRIVATE KEY-----",
                                            "-----END PRIVATE KEY-----"));
            return (RSAPrivateKey)
                    KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(encoded));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "app.auth.private-key 必须是 PKCS#8 RSA 私钥（PEM 或 Base64 DER）", exception);
        }
    }

    private static RSAPublicKey readPublicKey(String configured) {
        try {
            byte[] encoded =
                    Base64.getDecoder()
                            .decode(
                                    stripPem(
                                            required(configured, "public-key"),
                                            "-----BEGIN PUBLIC KEY-----",
                                            "-----END PUBLIC KEY-----"));
            return (RSAPublicKey)
                    KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(encoded));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "app.auth.public-key 必须是 X.509 RSA 公钥（PEM 或 Base64 DER）", exception);
        }
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少必需配置 app.auth." + name);
        }
        return value.strip();
    }

    private static String stripPem(String value, String begin, String end) {
        return value.replace(begin, "").replace(end, "").replaceAll("\\s", "");
    }
}
