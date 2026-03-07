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
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class WebSocketSessionManager {

    private final Map<Long, WebSocketSession> sessions = new ConcurrentHashMap<>();

    public void addSession(Long userId, WebSocketSession session) {
        sessions.put(userId, session);
        log.info("[WS-CONNECT] user={}", userId);
    }

    public void removeSession(Long userId) {
        sessions.remove(userId);
        log.info("[WS-DISCONNECT] user={}", userId);
    }

    public WebSocketSession getSession(Long userId) {
        return sessions.get(userId);
    }

    public void sendToUser(Long userId, String message) {

        WebSocketSession session = sessions.get(userId);

        if (session == null || !session.isOpen()) {
            log.debug("[WS-SKIP] user offline | userId={}", userId);
            return;
        }

        WebSocketMessage wsMessage = session.textMessage(message);

        session.send(Mono.just(wsMessage))
                .doOnError(e ->
                        log.error("[WS-SEND-ERROR] userId={} error={}",
                                userId, e.getMessage())
                )
                .subscribe();



        log.debug("[WS-SEND] userId={} payload={}", userId, message);
    }

    public void broadcast(String payload) {

        sessions.forEach((userId, session) -> {
            if (session != null && session.isOpen()) {
                session.send(Mono.just(session.textMessage(payload)))
                        .subscribe();
            }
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

                WebSocketSession session = sessions.get(targetUserId);

                if (session != null && session.isOpen()) {
                    String message = String.format(
                            "{\"type\":\"TYPING\",\"roomId\":%d,\"userId\":%d}",
                            roomId, senderId
                    );

                    log.debug("[WS-TYPING] Sending to user: {} message: {}",
                            targetUserId, message);

                    session.send(Mono.just(session.textMessage(message)))
                            .doOnError(e -> log.error(
                                    "[WS-TYPING-ERROR] Failed to send to user: {}",
                                    targetUserId, e
                            ))
                            .subscribe();
                } else {
                    log.debug("[WS-TYPING] User {} is not connected", targetUserId);
                }
            }
        } catch (Exception e) {
            log.error("[WS-TYPING] Error sending typing events", e);
        }
    }

    // Add this helper method for better debugging
    public void debugSessions() {
        log.info("[WS-DEBUG] Active sessions: {}", sessions.size());
        sessions.forEach((userId, session) -> {
            log.info("[WS-DEBUG] User: {}, Open: {}",
                    userId, session.isOpen());
        });
    }


}
