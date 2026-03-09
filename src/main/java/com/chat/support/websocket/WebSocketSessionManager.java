package com.chat.support.websocket;

import com.chat.support.entities.ChatRoomMember;
import com.chat.support.repo.ChatRoomMemberRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketSessionManager {

    public static final String WS_DISPATCH_CHANNEL = "ws:user-events";

    public static final class SessionHolder {
        private final WebSocketSession session;
        private final Sinks.Many<String> outboundSink;

        private SessionHolder(WebSocketSession session) {
            this.session = session;
            this.outboundSink = Sinks.many().unicast().onBackpressureBuffer();
        }
    }

    private final Map<Long, Set<SessionHolder>> sessions = new ConcurrentHashMap<>();
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public SessionHolder addSession(Long userId, WebSocketSession session) {
        SessionHolder holder = new SessionHolder(session);
        sessions.computeIfAbsent(userId, ignored -> ConcurrentHashMap.newKeySet()).add(holder);
        log.info("[WS-CONNECT] user={}", userId);
        return holder;
    }

    public Flux<WebSocketMessage> outboundFlux(SessionHolder holder) {
        return holder.outboundSink.asFlux().map(holder.session::textMessage);
    }

    public void removeSession(Long userId, WebSocketSession session) {
        Set<SessionHolder> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return;
        }

        Set<SessionHolder> matchedSessions = userSessions.stream()
                .filter(holder -> holder.session.getId().equals(session.getId()))
                .collect(Collectors.toSet());

        matchedSessions.forEach(holder -> holder.outboundSink.tryEmitComplete());
        userSessions.removeAll(matchedSessions);

        if (userSessions.isEmpty()) {
            sessions.remove(userId);
        }

        log.info("[WS-DISCONNECT] user={}", userId);
    }

    public WebSocketSession getSession(Long userId) {
        Set<SessionHolder> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return null;
        }

        return userSessions.stream()
                .map(holder -> holder.session)
                .filter(WebSocketSession::isOpen)
                .findFirst()
                .orElse(null);
    }

    public boolean hasActiveSession(Long userId) {
        Set<SessionHolder> userSessions = sessions.get(userId);
        return userSessions != null && userSessions.stream().anyMatch(holder -> holder.session.isOpen());
    }

    public void sendToUser(Long userId, String message) {
        dispatchViaRedis("DIRECT", userId, message);
    }

    public void broadcast(String payload) {
        dispatchViaRedis("BROADCAST", null, payload);
    }

    public void handleRedisDispatch(String rawMessage) {
        try {
            JsonNode node = objectMapper.readTree(rawMessage);
            String type = node.path("type").asText();
            String payload = node.path("payload").asText(null);

            if (payload == null || type == null || type.isBlank()) {
                log.warn("[WS-REDIS-DISPATCH-INVALID] message={}", rawMessage);
                return;
            }

            if ("DIRECT".equals(type)) {
                if (!node.has("userId") || node.get("userId").isNull()) {
                    log.warn("[WS-REDIS-DISPATCH-MISSING-USER] message={}", rawMessage);
                    return;
                }
                sendToUserLocal(node.get("userId").asLong(), payload);
                return;
            }

            if ("BROADCAST".equals(type)) {
                broadcastLocal(payload);
                return;
            }

            log.warn("[WS-REDIS-DISPATCH-UNKNOWN] type={} message={}", type, rawMessage);
        } catch (Exception ex) {
            log.error("[WS-REDIS-DISPATCH-ERROR] payload={} error={}", rawMessage, ex.getMessage(), ex);
        }
    }

    public void sendTypingToRoomExceptSender(
            Long roomId,
            Long senderId,
            ChatRoomMemberRepository memberRepo
    ) {
        try {
            List<ChatRoomMember> members = memberRepo.findAllByRoomId(roomId);

            log.info("[WS-TYPING] Room: {}, Sender: {}, Members: {}",
                    roomId, senderId, members.size());

            for (ChatRoomMember member : members) {
                Long targetUserId = member.getUser().getId();

                if (targetUserId.equals(senderId)) {
                    continue;
                }

                String message = String.format(
                        "{\"type\":\"TYPING\",\"roomId\":%d,\"userId\":%d}",
                        roomId, senderId
                );

                sendToUser(targetUserId, message);
            }
        } catch (Exception e) {
            log.error("[WS-TYPING] Error sending typing events", e);
        }
    }

    public void debugSessions() {
        int total = sessions.values().stream().mapToInt(Set::size).sum();
        log.info("[WS-DEBUG] Active user entries: {} active sessions: {}", sessions.size(), total);
        sessions.forEach((userId, userSessions) -> {
            long openSessions = userSessions.stream().filter(holder -> holder.session.isOpen()).count();
            log.info("[WS-DEBUG] User: {}, Sessions: {}, Open: {}",
                    userId, userSessions.size(), openSessions);
        });
    }

    private void dispatchViaRedis(String type, Long userId, String payload) {
        try {
            JsonNode dispatchMessage = objectMapper.createObjectNode()
                    .put("type", type)
                    .put("payload", payload);

            if (userId != null) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) dispatchMessage).put("userId", userId);
            }

            redisTemplate.convertAndSend(WS_DISPATCH_CHANNEL, dispatchMessage.toString());
        } catch (Exception ex) {
            log.error("[WS-REDIS-PUBLISH-ERROR] type={} userId={} error={}",
                    type, userId, ex.getMessage(), ex);

            // Local fallback keeps single-instance behavior if Redis Pub/Sub fails.
            if ("DIRECT".equals(type) && userId != null) {
                sendToUserLocal(userId, payload);
                return;
            }
            if ("BROADCAST".equals(type)) {
                broadcastLocal(payload);
            }
        }
    }

    private void sendToUserLocal(Long userId, String message) {
        Set<SessionHolder> userSessions = sessions.get(userId);
        if (userSessions == null || userSessions.isEmpty()) {
            log.debug("[WS-SKIP] user offline | userId={}", userId);
            return;
        }

        userSessions.stream()
                .filter(holder -> holder.session.isOpen())
                .forEach(holder -> enqueueToSession(userId, holder, message, "WS-SEND-QUEUE-FAIL"));

        log.debug("[WS-SEND] userId={} payload={}", userId, message);
    }

    private void broadcastLocal(String payload) {
        sessions.forEach((userId, userSessions) -> {
            if (userSessions == null) {
                return;
            }
            userSessions.stream()
                    .filter(holder -> holder.session.isOpen())
                    .forEach(holder -> enqueueToSession(userId, holder, payload, "WS-BROADCAST-QUEUE-FAIL"));
        });
    }

    private void enqueueToSession(Long userId, SessionHolder holder, String message, String failureLogCode) {
        Sinks.EmitResult result;
        synchronized (holder) {
            result = holder.outboundSink.tryEmitNext(message);
        }

        if (result == Sinks.EmitResult.FAIL_NON_SERIALIZED) {
            holder.outboundSink.emitNext(
                    message,
                    Sinks.EmitFailureHandler.busyLooping(Duration.ofMillis(50))
            );
            return;
        }

        if (result.isFailure()) {
            log.warn(
                    "[{}] userId={} sessionId={} result={}",
                    failureLogCode, userId, holder.session.getId(), result
            );
        }
    }
}
