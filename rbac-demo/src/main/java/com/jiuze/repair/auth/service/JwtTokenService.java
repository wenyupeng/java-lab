package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.config.AuthProperties;
import com.jiuze.repair.auth.domain.AuthSession;
import com.jiuze.repair.identity.domain.AppUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final AuthProperties properties;

    public JwtTokenService(JwtEncoder encoder, AuthProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public String issue(AppUser user, AuthSession session, Instant now) {
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(properties.issuer())
                        .audience(List.of(properties.audience()))
                        .subject(user.getId().toString())
                        .issuedAt(now)
                        .notBefore(now.minusSeconds(5))
                        .expiresAt(now.plus(properties.accessTokenTtl()))
                        .id(UUID.randomUUID().toString())
                        .claim("sid", session.getId().toString())
                        .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
