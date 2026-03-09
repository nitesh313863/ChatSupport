package com.chat.support.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class WsRedisSubscriber implements MessageListener {

    private final WebSocketSessionManager sessionManager;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        if (message == null || message.getBody() == null) {
            return;
        }

        try {
            String payload = new String(message.getBody(), StandardCharsets.UTF_8);
            sessionManager.handleRedisDispatch(payload);
        } catch (Exception ex) {
            log.error("[WS-REDIS-SUBSCRIBER-ERROR] error={}", ex.getMessage(), ex);
        }
    }
}
