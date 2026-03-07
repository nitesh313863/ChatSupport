package com.chat.support.websocket;

import com.chat.support.jwt.JwtUtil;
import com.chat.support.repo.ChatRoomMemberRepository;
import com.chat.support.service.ChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class ChatWebSocketHandler implements WebSocketHandler {

    private final JwtUtil jwtUtil;
    private final WebSocketSessionManager sessionManager;
    private final RedisTemplate<String, String> redisTemplate;
    private final ChatRoomMemberRepository chatRoomMemberRepository;
    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    private static final Duration ONLINE_TTL = Duration.ofSeconds(60);
    private static final Duration TYPING_TTL = Duration.ofSeconds(5);

    @Override
    public Mono<Void> handle(WebSocketSession session) {

        try {
            String query = session.getHandshakeInfo()
                    .getUri()
                    .getQuery();

            if (query == null || !query.startsWith("token=")) {
                log.warn("[WS-REJECT] Missing token");
                return session.close();
            }

            String token = query.substring(6);

            if (!jwtUtil.validateToken(token)) {
                log.warn("[WS-REJECT] Invalid token");
                return session.close();
            }

            Long userId = jwtUtil.extractUserId(token);
            String onlineKey = "online:user:" + userId;
            String activeRoomKey = "active:room:user:" + userId;

            log.info("[WS-CONNECT] user={}", userId);

            sessionManager.addSession(userId, session);

            Long count = redisTemplate.opsForValue().increment(onlineKey);
            redisTemplate.expire(onlineKey, ONLINE_TTL);

            if (count != null && count == 1) {
                sessionManager.broadcast("""
                    {
                      "type": "USER_ONLINE",
                      "userId": %d
                    }
                    """.formatted(userId));
            }

            Mono.fromRunnable(() -> {
                        chatService.markPendingMessagesDelivered(userId);
                        chatService.pushUnreadCountsSnapshot(userId);
                    })
                    .subscribeOn(Schedulers.boundedElastic())
                    .subscribe();

            return session.receive()
                    .doOnNext(message -> {
                        String payload = message.getPayloadAsText();
                        log.info("[WS-RECEIVED] User: {}, Payload: {}", userId, payload);

                        JsonNode payloadNode;
                        try {
                            payloadNode = objectMapper.readTree(payload);
                        } catch (Exception ex) {
                            log.warn("[WS-INVALID-PAYLOAD] user={} payload={}", userId, payload);
                            return;
                        }

                        String type = payloadNode.path("type").asText();
                        if (type == null || type.isBlank()) {
                            log.debug("[WS-UNHANDLED] user={} payload={}", userId, payload);
                            return;
                        }

                        switch (type) {
                            case "PING" -> {
                                redisTemplate.expire(onlineKey, ONLINE_TTL);
                                log.debug("[WS-PING] user={}", userId);
                            }
                            case "ROOM_OPEN" -> {
                                Long roomId = asLong(payloadNode, "roomId");
                                if (roomId != null) {
                                    redisTemplate.opsForValue().set(
                                            activeRoomKey,
                                            String.valueOf(roomId),
                                            ONLINE_TTL
                                    );
                                    sendRoomPresenceSnapshot(userId, roomId);
                                    log.debug("[WS-ROOM-OPEN] user={} roomId={}", userId, roomId);
                                } else {
                                    log.warn("[WS-ROOM-OPEN] Missing roomId user={} payload={}", userId, payload);
                                }
                            }
                            case "ROOM_CLOSE" -> {
                                Long roomId = asLong(payloadNode, "roomId");
                                redisTemplate.delete(activeRoomKey);
                                log.debug("[WS-ROOM-CLOSE] user={} roomId={}", userId, roomId);
                            }
                            case "TYPING" -> {
                                Long roomId = asLong(payloadNode, "roomId");
                                if (roomId != null) {
                                    redisTemplate.opsForValue().set(
                                            "typing:room:" + roomId + ":user:" + userId,
                                            String.valueOf(System.currentTimeMillis()),
                                            TYPING_TTL
                                    );

                                    sessionManager.sendTypingToRoomExceptSender(
                                            roomId,
                                            userId,
                                            chatRoomMemberRepository
                                    );
                                    log.debug("[WS-TYPING] roomId={} sender={}", roomId, userId);
                                } else {
                                    log.warn("[WS-TYPING] Missing roomId user={} payload={}", userId, payload);
                                }
                            }
                            default -> log.debug("[WS-UNHANDLED] user={} payload={}", userId, payload);
                        }
                    })
                    .doFinally(signal -> {
                        sessionManager.removeSession(userId, session);

                        Long remaining = redisTemplate.opsForValue().decrement(onlineKey);

                        if (remaining == null || remaining <= 0) {
                            redisTemplate.delete(onlineKey);
                            redisTemplate.delete(activeRoomKey);

                            long now = System.currentTimeMillis();
                            redisTemplate.opsForValue().set(
                                    "lastseen:user:" + userId,
                                    String.valueOf(now)
                            );

                            sessionManager.broadcast("""
                                {
                                  "type": "USER_OFFLINE",
                                  "userId": %d,
                                  "lastSeen": %d
                                }
                                """.formatted(userId, now));

                            log.info("[WS-OFFLINE] user={}", userId);
                        }

                        log.info("[WS-DISCONNECT] user={} remainingSessions={}",
                                userId, remaining);
                    })
                    .then();

        } catch (Exception e) {
            log.error("[WS-ERROR]", e);
            return session.close();
        }
    }

    private Long asLong(JsonNode node, String field) {
        if (node == null || !node.has(field)) {
            return null;
        }
        JsonNode valueNode = node.get(field);
        if (valueNode.isIntegralNumber()) {
            return valueNode.asLong();
        }
        if (valueNode.isTextual()) {
            try {
                return Long.parseLong(valueNode.asText());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private void sendRoomPresenceSnapshot(Long requesterUserId, Long roomId) {
        chatRoomMemberRepository.findAllByRoomId(roomId).forEach(member -> {
            Long targetUserId = member.getUser().getId();
            if (targetUserId.equals(requesterUserId)) {
                return;
            }

            if (sessionManager.hasActiveSession(targetUserId)) {
                sessionManager.sendToUser(
                        requesterUserId,
                        """
                        {
                          "type": "USER_ONLINE",
                          "userId": %d,
                          "roomId": %d
                        }
                        """.formatted(targetUserId, roomId)
                );
                return;
            }

            String lastSeenValue = redisTemplate.opsForValue().get("lastseen:user:" + targetUserId);
            long lastSeen = 0L;
            if (lastSeenValue != null) {
                try {
                    lastSeen = Long.parseLong(lastSeenValue);
                } catch (NumberFormatException ignored) {
                    // keep default lastSeen
                }
            }

            sessionManager.sendToUser(
                    requesterUserId,
                    """
                    {
                      "type": "USER_OFFLINE",
                      "userId": %d,
                      "roomId": %d,
                      "lastSeen": %d
                    }
                    """.formatted(targetUserId, roomId, lastSeen)
            );
        });
    }
}
