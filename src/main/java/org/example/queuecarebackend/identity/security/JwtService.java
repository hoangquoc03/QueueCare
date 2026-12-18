package org.example.queuecarebackend.identity.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.example.queuecarebackend.identity.entity.Account;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {
    private final SecretKey key;
    private final long accessTokenMinutes;
    private final String issuer;
    private final String audience;

    public JwtService(
            @Value("${queuecare.jwt.secret}") String secret,
            @Value("${queuecare.jwt.access-token-minutes:15}") long accessTokenMinutes,
            @Value("${queuecare.jwt.issuer:}") String issuer,
            @Value("${queuecare.jwt.audience:}") String audience
    ) {
        if (secret == null || secret.isBlank() || secret.length() < 32) {
            throw new IllegalStateException("QUEUECARE_JWT_SECRET must be configured with at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenMinutes = accessTokenMinutes;
        this.issuer = issuer == null || issuer.isBlank() ? null : issuer.trim();
        this.audience = audience == null || audience.isBlank() ? null : audience.trim();
    }

    public String generateAccessToken(Account account) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(account.getId().toString())
                .claim("email", account.getEmail())
                .claim("roles", account.getRoles().stream().map(Enum::name).toList())
                .claim("sessionVersion", account.getSessionVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTokenMinutes * 60)))
                .signWith(key);
        if (issuer != null) builder.issuer(issuer);
        if (audience != null) builder.audience().add(audience);
        return builder.compact();
    }

    public UUID parseAccountId(String token) {
        Claims claims = parseClaims(token);
        return UUID.fromString(claims.getSubject());
    }

    public Claims parseClaims(String token) {
        var parser = Jwts.parser().verifyWith(key);
        if (issuer != null) parser.requireIssuer(issuer);
        if (audience != null) parser.requireAudience(audience);
        Claims claims = parser.build().parseSignedClaims(token).getPayload();
        if (claims.getExpiration() == null) {
            throw new MalformedJwtException("JWT expiration claim is required");
        }
        return claims;
    }

    public long getAccessTokenSeconds() {
        return accessTokenMinutes * 60;
    }
}
