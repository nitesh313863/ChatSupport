package com.chat.support.jwt;

import com.chat.support.entities.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Slf4j
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}") // millis (eg: 86400000)
    private long expiration;

    @Value("${jwt.leeway}") // millis (eg: 30000)
    private long leeway;

    // ===================== KEY =====================
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);

        // HS512 requires minimum 64 bytes
        if (keyBytes.length < 64) {
            byte[] paddedKey = new byte[64];
            System.arraycopy(keyBytes, 0, paddedKey, 0, keyBytes.length);
            keyBytes = paddedKey;
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    // ===================== GENERATE TOKEN =====================
    public String generateToken(User user, String clientType) {

        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .setSubject(user.getPhone())          // ✅ phone as subject
                .claim("userId", user.getId())        // ✅ DB reference
                .claim("clientType", clientType)
                .claim("tokenType", "ACCESS")
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .setNotBefore(new Date(now.getTime() - leeway))
                .signWith(getSigningKey(), SignatureAlgorithm.HS512)
                .compact();
    }

    // ===================== PARSE CLAIMS =====================
    public Claims extractAllClaims(String token) {

        JwtParser parser = Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .setAllowedClockSkewSeconds(leeway / 1000)
                .build();

        Claims claims = parser.parseClaimsJws(token).getBody();
        validateTokenClaims(claims);
        return claims;
    }

    // ===================== VALIDATION =====================
    private void validateTokenClaims(Claims claims) {

        if (claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new JwtException("Token missing subject");
        }

        if (claims.getExpiration() == null) {
            throw new JwtException("Token missing expiration");
        }

        if (!"ACCESS".equals(claims.get("tokenType", String.class))) {
            throw new JwtException("Invalid token type");
        }

        if (claims.get("userId") == null) {
            throw new JwtException("Token missing userId");
        }
    }

    // ===================== EXTRACT HELPERS =====================
    public String extractPhone(String token) {
        return extractAllClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Object value = extractAllClaims(token).get("userId");

        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof String) {
            return Long.parseLong((String) value);
        }
        throw new JwtException("Invalid userId type");
    }

    public String extractClientType(String token) {
        return extractAllClaims(token).get("clientType", String.class);
    }

    public String extractTokenId(String token) {
        return extractAllClaims(token).getId();
    }

    public Date getExpirationDate(String token) {
        return extractAllClaims(token).getExpiration();
    }

    public boolean isTokenExpired(String token) {
        try {
            return getExpirationDate(token).before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    public boolean validateToken(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (JwtException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    // ===================== DEBUG =====================
    public Map<String, Object> getAllClaimsForDebug(String token) {
        try {
            Claims claims = extractAllClaims(token);
            Map<String, Object> map = new HashMap<>();
            claims.forEach(map::put);
            return map;
        } catch (Exception e) {
            return Map.of("error", e.getMessage());
        }
    }

    public long getTokenAge(String token) {
        Claims claims = extractAllClaims(token);
        return System.currentTimeMillis() - claims.getIssuedAt().getTime();
    }
}
