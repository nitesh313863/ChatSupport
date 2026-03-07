package com.chat.support.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Date;

@Component
@Slf4j
public class JwtAuthenticationManager implements ReactiveAuthenticationManager {

    private final CustomReactiveUserDetailsService userDetailsService;
    private final JwtUtil jwtUtil;
    private final JwtBlacklistService jwtBlacklistService;

    public JwtAuthenticationManager(CustomReactiveUserDetailsService userDetailsService,
                                    JwtUtil jwtUtil,
                                    JwtBlacklistService jwtBlacklistService) {
        this.userDetailsService = userDetailsService;
        this.jwtUtil = jwtUtil;
        this.jwtBlacklistService = jwtBlacklistService;
    }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        String authToken = authentication.getCredentials().toString();

        log.debug("Authenticating JWT token");

        // Use fully reactive approach without blocking calls
        return jwtBlacklistService.isBlacklisted(authToken)
                .flatMap(isBlacklisted -> {
                    if (Boolean.TRUE.equals(isBlacklisted)) {
                        log.warn("Attempted use of blacklisted JWT token");
                        return Mono.error(new BadCredentialsException("Token revoked"));
                    }

                    try {
                        // Validate token structure and signature
                        if (!jwtUtil.validateToken(authToken)) {
                            log.warn("Invalid JWT token structure or signature");
                            return Mono.error(new BadCredentialsException("Invalid token"));
                        }

                        // Extract and validate mobile
                        String mobile = jwtUtil.extractPhone(authToken);
                        log.debug("Extracted mobile from token: {}", mobile);

                        if (mobile == null || mobile.isEmpty()) {
                            log.warn("No mobile found in token");
                            return Mono.error(new BadCredentialsException("Invalid token: no subject"));
                        }

                        // Additional security checks
                        performAdditionalSecurityChecks(authToken);

                        // Load user details from database
                        return userDetailsService.findByUsername(mobile)
                                .map(userDetails -> {
                                    log.debug("User authenticated: {}, authorities: {}",
                                            userDetails.getUsername(), userDetails.getAuthorities());

                                    UsernamePasswordAuthenticationToken auth =
                                            new UsernamePasswordAuthenticationToken(
                                                    userDetails,
                                                    authToken,
                                                    userDetails.getAuthorities()
                                            );

                                    auth.setDetails(new JwtTokenDetails(
                                            jwtUtil.extractTokenId(authToken),
                                            jwtUtil.extractClientType(authToken),
                                            jwtUtil.getExpirationDate(authToken)
                                    ));

                                    return (Authentication) auth;
                                })
                                .onErrorResume(throwable -> {
                                    log.error("Error loading user details for {}: {}", mobile, throwable.getMessage());
                                    return Mono.error(new BadCredentialsException("User authentication failed"));
                                });

                    } catch (ExpiredJwtException e) {
                        log.warn("JWT token expired at: {}", e.getClaims().getExpiration());
                        return Mono.error(new BadCredentialsException("Token expired"));
                    } catch (JwtException e) {
                        log.warn("JWT authentication failed: {}", e.getMessage());
                        return Mono.error(new BadCredentialsException("Invalid token"));
                    } catch (Exception e) {
                        log.error("Unexpected error during JWT authentication: {}", e.getMessage(), e);
                        return Mono.error(new BadCredentialsException("Authentication failed"));
                    }
                });
    }
    private void performAdditionalSecurityChecks(String token) throws JwtException {
        // Check token age - reject very old tokens
        long tokenAge = jwtUtil.getTokenAge(token);
        long maxTokenAge = 7 * 24 * 60 * 60 * 1000L; // 7 days maximum
        if (tokenAge > maxTokenAge) {
            throw new JwtException("Token is too old");
        }

        // Check if token is about to expire (within 5 minutes)
        Date expiration = jwtUtil.getExpirationDate(token);
        long timeUntilExpiry = expiration.getTime() - System.currentTimeMillis();
        if (timeUntilExpiry < 5 * 60 * 1000L) { // 5 minutes
            log.debug("Token will expire soon: {} ms remaining", timeUntilExpiry);
        }
    }

    // Inner class to hold token details
    public static class JwtTokenDetails {
        private final String tokenId;
        private final String clientType;
        private final Date expiration;

        public JwtTokenDetails(String tokenId, String clientType, Date expiration) {
            this.tokenId = tokenId;
            this.clientType = clientType;
            this.expiration = expiration;
        }

        // Getters
        public String getTokenId() { return tokenId; }
        public String getClientType() { return clientType; }
        public Date getExpiration() { return expiration; }
    }
}