package com.chat.support.websocket;

import com.chat.support.entities.ChatRoomMember;
import com.chat.support.entities.User;
import com.chat.support.entities.UserContact;
import com.chat.support.jwt.JwtUtil;
import com.chat.support.repo.ChatRoomMemberRepository;
import com.chat.support.repo.UserContactRepository;
import com.chat.support.repo.UserRepository;
import com.chat.support.service.ChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;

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
    private final UserRepository userRepository;
    private final UserContactRepository userContactRepository;

    private static final Duration ONLINE_TTL = Duration.ofSeconds(60);
    private static final Duration TYPING_TTL = Duration.ofSeconds(5);

    @Override
    public Mono<Void> handle(WebSocketSession session) {

        try {
            String query = session.getHandshakeInfo().getUri().getQuery();
            String token = extractToken(query);

            if (token == null || token.isBlank()) {
                log.warn("[WS-REJECT] Missing token");
                return session.close(CloseStatus.BAD_DATA);
            }

            if (!jwtUtil.validateToken(token)) {
                log.warn("[WS-REJECT] Invalid token");
                return session.close(CloseStatus.POLICY_VIOLATION);
            }

            Long userId = jwtUtil.extractUserId(token);
            String onlineKey = "online:user:" + userId;
            String activeRoomKey = "active:room:user:" + userId;

            log.info("[WS-CONNECT] user={}", userId);

            WebSocketSessionManager.SessionHolder sessionHolder = sessionManager.addSession(userId, session);
            
            Mono<Boolean> initializeOnlinePresence = Mono.fromCallable(() -> {
                        String currentCount = redisTemplate.opsForValue().get(onlineKey);
                        long count = currentCount == null ? 0 : Long.parseLong(currentCount);
                        
                        if (count == 0) {
                            // First connection - set to 1
                            redisTemplate.opsForValue().set(onlineKey, "1", ONLINE_TTL);
                            return true; // isFirstConnection
                        } else {
                            // Already has session - increment
                            redisTemplate.opsForValue().increment(onlineKey);
                            redisTemplate.expire(onlineKey, ONLINE_TTL);
                            return false; // not first connection
                        }
                    })
                    .subscribeOn(Schedulers.boundedElastic());

            return initializeOnlinePresence
                    .flatMap(isFirstConnection -> {
                        // Send presence status of ALL contacts to the newly connected user
                        sendContactsPresenceStatus(userId);
                        
                        if (isFirstConnection) {
                            // Broadcast USER_ONLINE only on first connection
                            sessionManager.broadcast("""
                                {
                                  "type": "USER_ONLINE",
                                  "userId": %d
                                }
                                """.formatted(userId));
                            
                            log.info("[WS-ONLINE-BROADCAST] user={}", userId);
                        }

                        Mono.fromRunnable(() -> {
                                    chatService.markPendingMessagesDelivered(userId);
                                    chatService.pushUnreadCountsSnapshot(userId);
                                })
                                .subscribeOn(Schedulers.boundedElastic())
                                .subscribe();

                        Mono<Void> inbound = session.receive()
                                .filter(message -> message.getType() == WebSocketMessage.Type.TEXT)
                                .map(WebSocketMessage::getPayloadAsText)
                                .publishOn(Schedulers.boundedElastic())
                                .doOnNext(payload -> handleIncomingPayload(
                                        payload,
                                        userId,
                                        onlineKey,
                                        activeRoomKey
                                ))
                                .doOnError(error -> log.error(
                                        "[WS-INBOUND-ERROR] user={} sessionId={} error={}",
                                        userId, session.getId(), error.getMessage(), error
                                ))
                                .then();

                        Mono<Void> outbound = session.send(sessionManager.outboundFlux(sessionHolder))
                                .doOnError(error -> log.error(
                                        "[WS-OUTBOUND-ERROR] user={} sessionId={} error={}",
                                        userId, session.getId(), error.getMessage(), error
                                ));

                        return outbound.and(inbound)
                                .doOnError(error -> log.error(
                                        "[WS-PIPELINE-ERROR] user={} sessionId={} error={}",
                                        userId, session.getId(), error.getMessage(), error
                                ))
                                .doFinally(signal -> {
                                    session.closeStatus()
                                            .defaultIfEmpty(CloseStatus.NO_STATUS_CODE)
                                            .subscribe(status -> log.info(
                                                    "[WS-CLOSE-STATUS] user={} code={} reason={} signal={}",
                                                    userId,
                                                    status.getCode(),
                                                    status.getReason(),
                                                    signal
                                            ));
                                    handleDisconnectAsync(userId, onlineKey, activeRoomKey, session);
                                });
                    })
                    .onErrorResume(error -> {
                        log.error("[WS-INIT-ERROR] user={} sessionId={} error={}",
                                userId, session.getId(), error.getMessage(), error);
                        return session.close(CloseStatus.SERVER_ERROR);
                    });

        } catch (Exception e) {
            log.error("[WS-ERROR]", e);
            return session.close(CloseStatus.SERVER_ERROR);
        }
    }

    /**
     * Send the status of all contacts to the newly connected user
     */
    private void sendContactsPresenceStatus(Long userId) {
        try {
            // Get current user entity
            User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
            
            // Get all contacts of this user
            List<UserContact> contacts = userContactRepository.findAllByOwnerWithContact(currentUser);
            
            for (UserContact userContact : contacts) {
                User contactUser = userContact.getContact();
                Long contactId = contactUser.getId();
                
                // Check if contact is online
                String onlineCount = redisTemplate.opsForValue().get("online:user:" + contactId);
                boolean isOnline = onlineCount != null && !onlineCount.isBlank() && Long.parseLong(onlineCount) > 0;
                
                if (isOnline) {
                    // Send USER_ONLINE for this contact
                    String message = """
                        {
                          "type": "USER_ONLINE",
                          "userId": %d
                        }
                        """.formatted(contactId);
                    sessionManager.sendToUser(userId, message);
                } else {
                    // Send USER_OFFLINE with lastSeen for this contact
                    // First try Redis (fast)
                    String lastSeenValue = redisTemplate.opsForValue().get("lastseen:user:" + contactId);
                    Long lastSeen = null;
                    
                    if (lastSeenValue != null && !lastSeenValue.isBlank()) {
                        try {
                            lastSeen = Long.parseLong(lastSeenValue);
                        } catch (NumberFormatException ignored) {
                            // keep lastSeen as null
                        }
                    }
                    
                    // If not in Redis, fetch from database (fallback for persistence)
                    if (lastSeen == null || lastSeen <= 0) {
                        try {
                            Date dbLastSeen = contactUser.getLastSeen();
                            if (dbLastSeen != null) {
                                lastSeen = dbLastSeen.getTime();
                                log.debug("[DB-LASTSEEN] Fetched from database userId={} lastSeen={}", contactId, lastSeen);
                                
                                // Optionally cache it back to Redis for faster future access
                                redisTemplate.opsForValue().set(
                                    "lastseen:user:" + contactId,
                                    String.valueOf(lastSeen)
                                );
                            }
                        } catch (Exception ex) {
                            log.warn("[DB-LASTSEEN] Failed to fetch userId={} error={}", contactId, ex.getMessage());
                        }
                    }

                    String message;
                    if (lastSeen != null && lastSeen > 0) {
                        message = """
                            {
                              "type": "USER_OFFLINE",
                              "userId": %d,
                              "lastSeen": %d
                            }
                            """.formatted(contactId, lastSeen);
                    } else {
                        // User has never been online - send without lastSeen
                        message = """
                            {
                              "type": "USER_OFFLINE",
                              "userId": %d
                            }
                            """.formatted(contactId);
                    }
                    sessionManager.sendToUser(userId, message);
                }
            }
            
            log.info("[WS-CONTACTS-PRESENCE] Sent presence status for {} contacts to user={}", contacts.size(), userId);
        } catch (Exception ex) {
            log.error("[WS-CONTACTS-PRESENCE-ERROR] userId={} error={}", userId, ex.getMessage(), ex);
        }
    }

    private void handleIncomingPayload(
            String payload,
            Long userId,
            String onlineKey,
            String activeRoomKey
    ) {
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

        try {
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
        } catch (Exception ex) {
            log.error("[WS-HANDLE-ERROR] user={} type={} payload={} error={}",
                    userId, type, payload, ex.getMessage(), ex);
        }
    }

    private void handleDisconnect(Long userId, String onlineKey, String activeRoomKey, WebSocketSession session) {
        sessionManager.removeSession(userId, session);

        String currentCount = redisTemplate.opsForValue().get(onlineKey);
        long remaining = 0;

        if (currentCount != null) {
            remaining = Long.parseLong(currentCount) - 1;

            if (remaining <= 0) {
                redisTemplate.delete(onlineKey);
                redisTemplate.delete(activeRoomKey);

                long now = System.currentTimeMillis();
                
                // Save to Redis (for fast access)
                redisTemplate.opsForValue().set(
                        "lastseen:user:" + userId,
                        String.valueOf(now)
                );
                
                // Save to Database (for permanent storage)
                try {
                    userRepository.findById(userId).ifPresent(user -> {
                        user.setLastSeen(new Date(now));
                        userRepository.save(user);
                        log.debug("[DB-LASTSEEN] Saved to database userId={} lastSeen={}", userId, now);
                    });
                } catch (Exception ex) {
                    log.error("[DB-LASTSEEN] Failed to save userId={} error={}", userId, ex.getMessage(), ex);
                }

                sessionManager.broadcast("""
                        {
                          "type": "USER_OFFLINE",
                          "userId": %d,
                          "lastSeen": %d
                        }
                        """.formatted(userId, now));

                log.info("[WS-OFFLINE-BROADCAST] user={}", userId);
            } else {
                // Update the count
                redisTemplate.opsForValue().set(onlineKey, String.valueOf(remaining), ONLINE_TTL);
            }
        }

        log.info("[WS-DISCONNECT] user={} remainingSessions={}", userId, remaining);
    }

    private void handleDisconnectAsync(
            Long userId,
            String onlineKey,
            String activeRoomKey,
            WebSocketSession session
    ) {
        Mono.fromRunnable(() -> handleDisconnect(userId, onlineKey, activeRoomKey, session))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(error -> log.error(
                        "[WS-DISCONNECT-ERROR] user={} sessionId={} error={}",
                        userId, session.getId(), error.getMessage(), error
                ))
                .subscribe();
    }

    private String extractToken(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }

        for (String part : query.split("&")) {
            if (part.startsWith("token=")) {
                String rawToken = part.substring("token=".length());
                return URLDecoder.decode(rawToken, StandardCharsets.UTF_8);
            }
        }

        return null;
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
