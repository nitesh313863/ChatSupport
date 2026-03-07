package com.chat.support.jwt;

import com.chat.support.entities.User;
import com.chat.support.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
@Slf4j
@RequiredArgsConstructor
public class JwtWebFilter implements WebFilter {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {

        String authHeader =
                exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return chain.filter(exchange);
        }

        String token = authHeader.substring(7);

        return Mono.fromCallable(() -> {

                    if (!jwtUtil.validateToken(token)) {
                        log.warn("[JWT] Invalid token");
                        return null;
                    }

                    Long userId = jwtUtil.extractUserId(token);

                    return userRepository.findById(userId).orElse(null);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(user -> {

                    if (user != null) {
                        exchange.getAttributes().put("AUTH_USER", user);
                        log.debug("[JWT] Authenticated userId={}", user.getId());
                    } else {
                        log.warn("[JWT] User not found for token");
                    }
                    return chain.filter(exchange);
                });
    }
}
