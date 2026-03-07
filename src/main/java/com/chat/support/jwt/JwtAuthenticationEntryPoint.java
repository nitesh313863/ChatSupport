package com.chat.support.jwt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

@Component
@Slf4j
public class JwtAuthenticationEntryPoint implements ServerAuthenticationEntryPoint {

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException authException) {
        log.warn("[AUTH-ENTRY] path={} error={}",
                exchange.getRequest().getPath().value(),
                authException != null ? authException.getMessage() : "unauthorized");
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String message = "Unauthorized access";
        if (authException != null && authException.getMessage() != null) {
            if (authException.getMessage().contains("expired")) {
                message = "Token expired, please login again";
            } else if (authException.getMessage().contains("Invalid token")) {
                message = "Invalid token";
            } else if (authException.getMessage().contains("Not Authenticated")) {
                message = "Not authenticated";
            }
        }

        String jsonResponse = String.format(
                "{\"status\": 401, \"error\": \"Unauthorized\", \"message\": \"%s\", \"path\": \"%s\"}",
                message,
                exchange.getRequest().getPath().value()
        );

        byte[] bytes = jsonResponse.getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(Mono.just(exchange.getResponse()
                .bufferFactory().wrap(bytes)));
    }
}
