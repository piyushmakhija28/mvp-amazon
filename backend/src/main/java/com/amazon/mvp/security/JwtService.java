package com.amazon.mvp.security;

import com.amazon.mvp.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Service responsible for generating and validating signed JWT access tokens.
 */
@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long accessExpirationSeconds;

    /**
     * Initializes the JWT service with signing secret and expiration configuration.
     *
     * @param secret                  HMAC-SHA signing secret
     * @param accessExpirationSeconds access token lifetime in seconds
     */
    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-expiration-seconds:3600}") long accessExpirationSeconds) {
        if (accessExpirationSeconds <= 0) {
            throw new IllegalArgumentException("JWT access expiration must be positive");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationSeconds = accessExpirationSeconds;
    }

    /**
     * Generates a signed JWT access token for the given user.
     *
     * @param user authenticated user
     * @return compact JWT string
     */
    public String generateAccessToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessExpirationSeconds * 1000L);
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Extracts the subject email from a valid JWT token.
     *
     * @param token compact JWT string
     * @return subject email
     */
    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Validates token signature and expiration against the given username.
     *
     * @param token    compact JWT string
     * @param username expected subject email
     * @return true if token is valid and unexpired
     */
    public boolean isTokenValid(String token, String username) {
        Claims claims = parseClaims(token);
        return claims.getSubject().equalsIgnoreCase(username)
                && claims.getExpiration().after(new Date());
    }

    /**
     * Returns configured access token expiration in seconds.
     *
     * @return expiration seconds
     */
    public int getAccessExpirationSeconds() {
        return (int) accessExpirationSeconds;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
