package com.chat.support.websocket;

import com.chat.support.jwt.JwtUtil;
import com.chat.support.repo.ChatRoomMemberRepository;
import com.chat.support.service.ChatService;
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

    private static final Duration ONLINE_TTL = Duration.ofSeconds(60);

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

            // Store WS session
            sessionManager.addSession(userId, session);

            //  Multi-device count
            Long count = redisTemplate.opsForValue().increment(onlineKey);
            redisTemplate.expire(onlineKey, ONLINE_TTL);

            //  Broadcast ONLINE only once
            if (count != null && count == 1) {
                sessionManager.broadcast("""
                    {
                      "type": "USER_ONLINE",
                      "userId": %d
                    }
                    """.formatted(userId));
            }

            Mono.fromRunnable(() -> chatService.markPendingMessagesDelivered(userId))
                    .subscribeOn(Schedulers.boundedElastic())
                    .subscribe();

            return session.receive()
                    .doOnNext(message -> {

                        String payload = message.getPayloadAsText();
                        boolean handled = false;

                        log.info("[WS-RECEIVED] User: {}, Payload: {}", userId, payload);

                        // 🔁 HEARTBEAT
                        if (payload.contains("\"type\":\"PING\"")) {
                            redisTemplate.expire(onlineKey, ONLINE_TTL);
                            log.debug("[WS-PING] user={}", userId);
                            handled = true;
                            return;
                        }

                        if (payload.contains("\"type\":\"ROOM_OPEN\"")) {
                            Long roomId = extractLong(payload, "roomId");
                            if (roomId != null) {
                                redisTemplate.opsForValue().set(
                                        activeRoomKey,
                                        String.valueOf(roomId),
                                        ONLINE_TTL
                                );
                                sendRoomPresenceSnapshot(userId, roomId);
                                log.debug("[WS-ROOM-OPEN] user={} roomId={}", userId, roomId);
                            }
                            handled = true;
                            return;
                        }

                        if (payload.contains("\"type\":\"ROOM_CLOSE\"")) {
                            Long roomId = extractLong(payload, "roomId");
                            redisTemplate.delete(activeRoomKey);
                            log.debug("[WS-ROOM-CLOSE] user={} roomId={}", userId, roomId);
                            handled = true;
                            return;
                        }

                        // ✍️ TYPING EVENT
                        if (payload.contains("\"type\":\"TYPING\"")) {

                            Long roomId = extractLong(payload, "roomId");

                            if (roomId != null) {
                                sessionManager.sendTypingToRoomExceptSender(
                                        roomId,
                                        userId,
                                        chatRoomMemberRepository
                                );

                                log.debug("[WS-TYPING] roomId={} sender={}", roomId, userId);
                            } else {
                                log.warn("[WS-TYPING] Missing roomId user={} payload={}", userId, payload);
                            }
                            handled = true;
                        }

                        if (!handled) {
                            log.debug("[WS-UNHANDLED] user={} payload={}", userId, payload);
                        }
                    })
                    .doFinally(signal -> {

                        // Remove WS session
                        sessionManager.removeSession(userId, session);

                        //  Decrement device count
                        Long remaining = redisTemplate.opsForValue().decrement(onlineKey);

                        // Last device disconnected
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

    private Long extractLong(String json, String key) {
        try {
            String val = json.split("\"" + key + "\":")[1]
                    .split(",|}")[0]
                    .trim();
            return Long.parseLong(val);
        } catch (Exception e) {
            return null;
        }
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
                    // ignore parse error and keep default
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
