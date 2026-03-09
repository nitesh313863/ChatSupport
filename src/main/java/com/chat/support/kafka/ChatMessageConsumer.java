package com.chat.support.kafka;

import com.chat.support.entities.*;
import com.chat.support.enumerated.DeliveryStatus;
import com.chat.support.enumerated.MessageType;
import com.chat.support.repo.*;
import com.chat.support.service.ChatService;
import com.chat.support.serviceImp.ChatListCacheService;
import com.chat.support.websocket.WebSocketSessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMessageConsumer {

    private final MessageRepository messageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final UserRepository userRepository;
    private final MessageStatusRepository messageStatusRepository;
    private final MediaRepository mediaRepository;
    private final WebSocketSessionManager sessionManager;
    private final ChatListCacheService chatListCacheService;
    private final RedisTemplate<String, String> redisTemplate;
    private final ChatService chatService;

    @KafkaListener(
            topics = "chat-messages"
    )
    public void consume(ChatMessagePayload payload, Acknowledgment acknowledgment) {
        final String traceId = generateTraceId();
        MDC.put("traceId", traceId);
        final long startTime = System.currentTimeMillis();

        try {
            log.info("[KAFKA-CONSUME-START] room={} sender={} receiver={} traceId={}",
                    payload.getRoomId(),
                    payload.getSenderId(),
                    payload.getReceiverId(),
                    traceId);

            if (payload.getReceiverId() == null) {
                log.warn("[KAFKA-CONSUME-SKIP] reason=receiver_null room={} sender={} traceId={}",
                        payload.getRoomId(),
                        payload.getSenderId(),
                        traceId);
                acknowledgment.acknowledge();
                return;
            }

            ChatRoom room = chatRoomRepository.findById(payload.getRoomId())
                    .orElseThrow(() -> new IllegalArgumentException("Room not found"));
            User sender = userRepository.findById(payload.getSenderId())
                    .orElseThrow(() -> new IllegalArgumentException("Sender not found"));
            User receiver = userRepository.findById(payload.getReceiverId())
                    .orElseThrow(() -> new IllegalArgumentException("Receiver not found"));

            Message message = new Message();
            message.setRoom(room);
            message.setSender(sender);
            MessageType messageType = resolveMessageType(payload.getMessageType());
            message.setType(messageType);
            message.setContent(payload.getMessage());

            messageRepository.save(message);
            saveMediaIfPresent(message, payload);

            boolean receiverOnline = isUserOnline(receiver.getId());
            DeliveryStatus receiverStatus = receiverOnline ? DeliveryStatus.DELIVERED : DeliveryStatus.SENT;

            saveStatus(message, sender, DeliveryStatus.SENT);
            saveStatus(message, receiver, receiverStatus);

            pushToUser(sender.getId(), message, payload, payload.getReceiverId(), receiverStatus);
            if (receiverOnline) {
                pushToUser(receiver.getId(), message, payload, payload.getReceiverId(), DeliveryStatus.DELIVERED);
            }
            sendUnreadCount(receiver.getId(), room.getId());
            chatListCacheService.evictUsers(sender.getId(), receiver.getId());
            
            // Evict message cache for this room to force refresh on next paginated request
            chatService.evictMessageCache(room.getId());

            long duration = System.currentTimeMillis() - startTime;
            log.info("[KAFKA-CONSUME-SUCCESS] room={} sender={} receiver={} duration={}ms traceId={}",
                    payload.getRoomId(),
                    payload.getSenderId(),
                    payload.getReceiverId(),
                    duration,
                    traceId);

            // Manual ack mode: commit offset only after successful processing
            acknowledgment.acknowledge();
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("[KAFKA-CONSUME-ERROR] room={} sender={} receiver={} error={} duration={}ms traceId={}",
                    payload.getRoomId(),
                    payload.getSenderId(),
                    payload.getReceiverId(),
                    ex.getMessage(),
                    duration,
                    traceId,
                    ex);
            throw ex;
        } finally {
            MDC.clear();
        }
    }

    private void saveStatus(Message message, User user, DeliveryStatus status) {
        MessageStatus ms = new MessageStatus();
        ms.setMessage(message);
        ms.setUser(user);
        ms.setStatus(status);
        messageStatusRepository.save(ms);
    }

    private void saveMediaIfPresent(Message message, ChatMessagePayload payload) {
        if (payload.getMediaBase64() == null || payload.getMediaBase64().isBlank()) {
            return;
        }

        Media media = new Media();
        media.setMessage(message);
        media.setFileUrl(payload.getMediaBase64());
        media.setFileType(payload.getMimeType());
        media.setFileName(payload.getFileName());
        media.setFileSize(estimateBase64FileSize(payload.getMediaBase64()));
        mediaRepository.save(media);
    }

    private MessageType resolveMessageType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return MessageType.TEXT;
        }

        try {
            return MessageType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return MessageType.TEXT;
        }
    }

    private Long estimateBase64FileSize(String base64) {
        if (base64 == null || base64.isBlank()) {
            return 0L;
        }
        return Math.max(0L, (base64.length() * 3L) / 4L);
    }

    private boolean isUserOnline(Long userId) {
        try {
            String onlineCount = redisTemplate.opsForValue().get("online:user:" + userId);
            if (onlineCount == null) {
                return false;
            }
            return Long.parseLong(onlineCount) > 0;
        } catch (Exception ex) {
            log.warn("[ONLINE-CHECK-FAILED] userId={} error={}", userId, ex.getMessage());
            return sessionManager.hasActiveSession(userId);
        }
    }

    private void pushToUser(
            Long userId,
            Message message,
            ChatMessagePayload payload,
            Long receiverId,
            DeliveryStatus deliveryStatus
    ) {
        long epochMillis = message.getCreateDateTime()
                .toInstant()
                .toEpochMilli();

        String safeContent = message.getContent();

        String json = """
    {
      "type": "MESSAGE",
      "messageId": %d,
      "roomId": %d,
      "senderId": %d,
      "content": %s,
      "messageType": "%s",
      "sentAt": %d,
      "receiverId":%d,
      "mediaBase64": %s,
      "fileName": %s,
      "mimeType": %s,
      "deliveryStatus": "%s",
      "delivered": %s,
      "read": false
    }
    """.formatted(
                message.getId(),
                message.getRoom().getId(),
                message.getSender().getId(),
                jsonValue(safeContent),
                message.getType().name(),
                epochMillis,
                receiverId,
                jsonValue(payload.getMediaBase64()),
                jsonValue(payload.getFileName()),
                jsonValue(payload.getMimeType()),
                deliveryStatus.name(),
                deliveryStatus == DeliveryStatus.DELIVERED || deliveryStatus == DeliveryStatus.READ
        );

        sessionManager.sendToUser(userId, json);
    }

    private void sendUnreadCount(Long userId, Long roomId) {
        long unreadCount = messageStatusRepository.countUnread(userId, roomId);
        sessionManager.sendToUser(
                userId,
                """
                {
                  "type": "UNREAD_COUNT",
                  "roomId": %d,
                  "unreadCount": %d
                }
                """.formatted(roomId, unreadCount)
        );
    }

    private String jsonValue(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + escapeJson(value) + "\"";
    }

    private String escapeJson(String value) {
        if (value == null) {
            return null;
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }


    private String generateTraceId() {
        return "TRACE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
