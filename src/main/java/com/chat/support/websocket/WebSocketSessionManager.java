package com.chat.support.websocket;

import com.chat.support.entities.ChatRoomMember;
import com.chat.support.repo.ChatRoomMemberRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class WebSocketSessionManager {

    private final Map<Long, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    public void addSession(Long userId, WebSocketSession session) {
        sessions.computeIfAbsent(userId, ignored -> ConcurrentHashMap.newKeySet()).add(session);
        log.info("[WS-CONNECT] user={}", userId);
    }

    public void removeSession(Long userId, WebSocketSession session) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return;
        }

        userSessions.remove(session);
        if (userSessions.isEmpty()) {
            sessions.remove(userId);
        }

        log.info("[WS-DISCONNECT] user={}", userId);
    }

    public WebSocketSession getSession(Long userId) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return null;
        }

        return userSessions.stream()
                .filter(WebSocketSession::isOpen)
                .findFirst()
                .orElse(null);
    }

    public boolean hasActiveSession(Long userId) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        return userSessions != null && userSessions.stream().anyMatch(WebSocketSession::isOpen);
    }

    public void sendToUser(Long userId, String message) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null || userSessions.isEmpty()) {
            log.debug("[WS-SKIP] user offline | userId={}", userId);
            return;
        }

        userSessions.stream()
                .filter(WebSocketSession::isOpen)
                .forEach(session -> {
                    WebSocketMessage wsMessage = session.textMessage(message);
                    session.send(Mono.just(wsMessage))
                            .doOnError(e ->
                                    log.error("[WS-SEND-ERROR] userId={} error={}",
                                            userId, e.getMessage())
                            )
                            .subscribe();
                });

        log.debug("[WS-SEND] userId={} payload={}", userId, message);
    }

    public void broadcast(String payload) {
        sessions.forEach((userId, userSessions) -> {
            if (userSessions == null) {
                return;
            }
            userSessions.stream()
                    .filter(WebSocketSession::isOpen)
                    .forEach(session -> session.send(Mono.just(session.textMessage(payload))).subscribe());
        });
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

                // Skip sender
                if (targetUserId.equals(senderId)) {
                    continue;
                }

                Set<WebSocketSession> userSessions = sessions.get(targetUserId);

                if (userSessions == null || userSessions.isEmpty()) {
                    log.debug("[WS-TYPING] User {} is not connected", targetUserId);
                    continue;
                }

                String message = String.format(
                        "{\"type\":\"TYPING\",\"roomId\":%d,\"userId\":%d}",
                        roomId, senderId
                );

                log.debug("[WS-TYPING] Sending to user: {} message: {}",
                        targetUserId, message);

                userSessions.stream()
                        .filter(WebSocketSession::isOpen)
                        .forEach(session -> session.send(Mono.just(session.textMessage(message)))
                                .doOnError(e -> log.error(
                                        "[WS-TYPING-ERROR] Failed to send to user: {}",
                                        targetUserId, e
                                ))
                                .subscribe());
            }
        } catch (Exception e) {
            log.error("[WS-TYPING] Error sending typing events", e);
        }
    }

    public void debugSessions() {
        int total = sessions.values().stream().mapToInt(Set::size).sum();
        log.info("[WS-DEBUG] Active user entries: {} active sessions: {}", sessions.size(), total);
        sessions.forEach((userId, userSessions) -> {
            long openSessions = userSessions.stream().filter(WebSocketSession::isOpen).count();
            log.info("[WS-DEBUG] User: {}, Sessions: {}, Open: {}",
                    userId, userSessions.size(), openSessions);
        });
    }
}
