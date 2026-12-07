package com.strrs.security;

import com.strrs.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessMinutes;
    private final long refreshDays;
    private final String issuer;
    private final String secret;

    public JwtService(@Value("${strrs.jwt.secret}") String secret,
                      @Value("${strrs.jwt.access-token-minutes:30}") long accessMinutes,
                      @Value("${strrs.jwt.refresh-token-days:7}") long refreshDays,
                      @Value("${strrs.jwt.issuer:strrs}") String issuer) {
        this.secret = secret;
        this.key = buildKey(secret);
        this.accessMinutes = accessMinutes;
        this.refreshDays = refreshDays;
        this.issuer = issuer;
    }

    private SecretKey buildKey(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            try {
                bytes = MessageDigest.getInstance("SHA-256").digest(bytes);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("Unable to initialise JWT signing key", e);
            }
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .issuer(issuer)
                .claim("uid", user.getId())
                .claim("role", user.getRole().getName().name())
                .claim("type", TOKEN_TYPE_ACCESS)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessMinutes * 60)))
                .signWith(key)
                .compact();
    }

    public String generateRefreshToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .issuer(issuer)
                .claim("uid", user.getId())
                .claim("role", user.getRole().getName().name())
                .claim("type", TOKEN_TYPE_REFRESH)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(refreshDays * 24 * 60 * 60)))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenType(Claims claims, String type) {
        return type.equals(claims.get("type", String.class));
    }

    public long getAccessTtlSeconds() {
        return accessMinutes * 60;
    }

    public long getRefreshTtlSeconds() {
        return refreshDays * 24 * 60 * 60;
    }

    public long getRefreshDays() {
        return refreshDays;
    }

    public boolean isSecretWeak() {
        return secret != null && secret.getBytes(StandardCharsets.UTF_8).length < 32;
    }
}
