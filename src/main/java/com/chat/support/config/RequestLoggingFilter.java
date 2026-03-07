package com.chat.support.config;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Slf4j
@Component
public class RequestLoggingFilter implements WebFilter {

    private static final String TRACE_HEADER = "X-Trace-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String traceId = exchange.getRequest().getHeaders().getFirst(TRACE_HEADER);
        if (traceId == null || traceId.trim().isEmpty()) {
            traceId = generateTraceId();
        }

        long startTime = System.currentTimeMillis();
        MDC.put("traceId", traceId);
        exchange.getResponse().getHeaders().add(TRACE_HEADER, traceId);

        log.info("[HTTP-START] method={} path={} traceId={}",
                exchange.getRequest().getMethod(),
                exchange.getRequest().getURI().getPath(),
                traceId);

        String finalTraceId = traceId;
        String finalTraceId1 = traceId;
        return chain.filter(exchange)
                .doOnSuccess(unused -> logResponse(exchange, startTime, finalTraceId, null))
                .doOnError(ex -> logResponse(exchange, startTime, finalTraceId1, ex))
                .doFinally(signalType -> MDC.clear());
    }

    private void logResponse(ServerWebExchange exchange, long startTime, String traceId, Throwable ex) {
        long duration = System.currentTimeMillis() - startTime;
        Integer statusCode = exchange.getResponse().getStatusCode() != null
                ? exchange.getResponse().getStatusCode().value()
                : null;

        if (ex == null) {
            log.info("[HTTP-END] status={} duration={}ms traceId={}",
                    statusCode,
                    duration,
                    traceId);
        } else {
            log.error("[HTTP-ERROR] status={} duration={}ms traceId={} error={}",
                    statusCode,
                    duration,
                    traceId,
                    ex.getMessage(),
                    ex);
        }
    }

    private String generateTraceId() {
        return "TRACE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
