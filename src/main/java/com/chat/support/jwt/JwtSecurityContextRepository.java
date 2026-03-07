package com.chat.support.jwt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.context.ServerSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Slf4j
public class JwtSecurityContextRepository implements ServerSecurityContextRepository {

    private final JwtAuthenticationManager authenticationManager;

    public JwtSecurityContextRepository(JwtAuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @Override
    public Mono<Void> save(ServerWebExchange exchange, org.springframework.security.core.context.SecurityContext context) {
        return Mono.empty();
    }

    @Override
    public Mono<org.springframework.security.core.context.SecurityContext> load(ServerWebExchange exchange) {
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            log.debug("Found JWT token in request");

            Authentication auth = new UsernamePasswordAuthenticationToken(token, token);

            return authenticationManager.authenticate(auth)
                    .map(authentication -> {
                        log.debug("Authentication successful for user: {}", authentication.getPrincipal());
                        org.springframework.security.core.context.SecurityContext context =
                                new org.springframework.security.core.context.SecurityContextImpl();
                        context.setAuthentication(authentication);
                        return context;
                    })
                    .doOnError(e -> log.warn("Authentication failed: {}", e.getMessage()))
                    .onErrorResume(e -> {
                        // Return empty context on authentication failure
                        log.debug("Returning empty security context due to authentication failure");
                        return Mono.empty();
                    });
        }

        log.debug("No JWT token found in request");
        return Mono.empty();
    }
}