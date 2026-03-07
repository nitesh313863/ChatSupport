package com.chat.support.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
@Slf4j
public class JwtBlacklistService {

    private final ConcurrentMap<String, Long> blacklistedTokens = new ConcurrentHashMap<>();

    @Autowired
    private JwtUtil jwtUtil;

    public Mono<Boolean> blacklistToken(String token) {
        try {
            Claims claims = jwtUtil.extractAllClaims(token);
            String jti = claims.getId(); // JWT ID
            Date expiration = claims.getExpiration();

            long ttl = expiration.getTime() - System.currentTimeMillis();

            if (ttl > 0) {
                blacklistedTokens.put(jti, expiration.getTime());
                log.debug("Token blacklisted: {}", jti);
                return Mono.just(true);
            }
            return Mono.just(false);
        } catch (JwtException e) {
            log.warn("Cannot blacklist invalid token: {}", e.getMessage());
            return Mono.just(false);
        }
    }

    public Mono<Boolean> isBlacklisted(String token) {
        try {
            Claims claims = jwtUtil.extractAllClaims(token);
            String jti = claims.getId();

            Long expirationTime = blacklistedTokens.get(jti);
            if (expirationTime != null) {
                // Check if blacklist entry is still valid
                if (expirationTime > System.currentTimeMillis()) {
                    return Mono.just(true);
                } else {
                    // Remove expired entry
                    blacklistedTokens.remove(jti);
                }
            }
            return Mono.just(false);
        } catch (JwtException e) {
            return Mono.just(true); // Consider invalid tokens as blacklisted
        }
    }

    public Mono<Long> getBlacklistedTokenCount() {
        return Mono.just((long) blacklistedTokens.size());
    }

    // Clean up expired blacklist entries every hour
    @Scheduled(fixedRate = 60 * 60 * 1000) // 1 hour
    public void cleanupExpiredBlacklistEntries() {
        long currentTime = System.currentTimeMillis();
        int initialSize = blacklistedTokens.size();

        blacklistedTokens.entrySet().removeIf(entry -> entry.getValue() <= currentTime);

        int removedCount = initialSize - blacklistedTokens.size();
        if (removedCount > 0) {
            log.debug("Cleaned up {} expired blacklist entries", removedCount);
        }
    }
}