package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.request.SendPrivateMessageRequestDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.ChatRoom;
import com.chat.support.entities.ChatRoomMember;
import com.chat.support.entities.User;
import com.chat.support.enumerated.MessageType;
import com.chat.support.exception.ApisException;
import com.chat.support.kafka.MessageProducer;
import com.chat.support.repo.BlockedUserRepository;
import com.chat.support.repo.ChatRoomMemberRepository;
import com.chat.support.repo.ChatRoomRepository;
import com.chat.support.service.PrivateChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrivateChatServiceImp implements PrivateChatService {

    private final BlockedUserRepository blockedUserRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMemberRepository chatRoomMemberRepository;
    private final MessageProducer messageProducer;
    private static final int MAX_BASE64_LENGTH = 900_000;


    @Override
    public Mono<ResponseModel<Object>> sendPrivateMessage(
            SendPrivateMessageRequestDto req,
            User sender) {

        return Mono.fromCallable(() -> {
            final String traceId = generateTraceId();
            MDC.put("traceId", traceId);
            final long startTime = System.currentTimeMillis();

            try {
                log.info("[PRIVATE-MSG-START] sender={} roomId={} traceId={}",
                        sender.getId(),
                        req.getRoomId(),
                        traceId);

                // Validate roomId
                if (req.getRoomId() == null) {
                    throw new ApisException(
                            "RoomId is required",
                            ApplicationConstant.BAD_REQUEST_CODE
                    );
                }

                // Fetch room
                ChatRoom room = chatRoomRepository.findById(req.getRoomId())
                        .orElseThrow(() -> new ApisException(
                                "Chat room not found",
                                ApplicationConstant.NOT_FOUND_CODE
                        ));

                // Validate sender membership
                chatRoomMemberRepository.findByRoomAndUser(room, sender)
                        .orElseThrow(() -> new ApisException(
                                "You are not a member of this chat",
                                ApplicationConstant.FORBIDDEN_CODE
                        ));

                // Derive receiver from room
                User receiver = getReceiverFromRoom(room, sender);

                // Block check
                if (blockedUserRepository.findByUserAndBlockedUser(sender, receiver).isPresent()
                        || blockedUserRepository.findByUserAndBlockedUser(receiver, sender).isPresent()) {
                    throw new ApisException(
                            "Messaging not allowed. User is blocked.",
                            ApplicationConstant.FORBIDDEN_CODE
                    );
                }

                MessageType messageType = resolveMessageType(req.getMessageType());
                String normalizedBase64 = normalizeMediaBase64(req.getMediaBase64());
                String normalizedMessage = normalizeMessageContent(req.getMessage(), messageType);

                if (messageType == MessageType.TEXT && normalizedMessage.isBlank()) {
                    throw new ApisException(
                            "Message is required for text type",
                            ApplicationConstant.BAD_REQUEST_CODE
                    );
                }

                if (messageType != MessageType.TEXT && normalizedBase64 == null) {
                    throw new ApisException(
                            "mediaBase64 is required for non-text messages",
                            ApplicationConstant.BAD_REQUEST_CODE
                    );
                }

                // Send to Kafka
                messageProducer.sendPrivateMessage(
                        room.getId(),
                        sender.getId(),
                        receiver.getId(),
                        normalizedMessage,
                        messageType.name(),
                        normalizedBase64,
                        req.getFileName(),
                        req.getMimeType()
                );

                long duration = System.currentTimeMillis() - startTime;
                log.info("[PRIVATE-MSG-SUCCESS] sender={} receiver={} roomId={} duration={}ms traceId={}",
                        sender.getId(),
                        receiver.getId(),
                        room.getId(),
                        duration,
                        traceId);

                return ResponseModel.success("Message sent", null);
            } catch (ApisException ex) {
                long duration = System.currentTimeMillis() - startTime;
                log.warn("[PRIVATE-MSG-ERROR] sender={} roomId={} error={} duration={}ms traceId={}",
                        sender.getId(),
                        req.getRoomId(),
                        ex.getMessage(),
                        duration,
                        traceId,
                        ex);
                throw ex;
            } catch (Exception ex) {
                long duration = System.currentTimeMillis() - startTime;
                log.error("[PRIVATE-MSG-UNEXPECTED] sender={} roomId={} error={} duration={}ms traceId={}",
                        sender.getId(),
                        req.getRoomId(),
                        ex.getMessage(),
                        duration,
                        traceId,
                        ex);
                throw new ApisException(
                        "Failed to send message",
                        ApplicationConstant.EXTERNAL_SERVICE_ERROR
                );
            } finally {
                MDC.clear();
            }

        }).subscribeOn(Schedulers.boundedElastic());
    }



    private User getReceiverFromRoom(ChatRoom room, User sender) {
        return chatRoomMemberRepository.findAllByRoom(room).stream()
                .map(ChatRoomMember::getUser)
                .filter(user -> !user.getId().equals(sender.getId()))
                .findFirst()
                .orElseThrow(() -> new ApisException(
                        "Receiver not found in room",
                        ApplicationConstant.EXTERNAL_SERVICE_ERROR
                ));
    }

    private MessageType resolveMessageType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return MessageType.TEXT;
        }

        try {
            return MessageType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApisException(
                    "Unsupported messageType: " + rawType,
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }
    }

    private String normalizeMediaBase64(String mediaBase64) {
        if (mediaBase64 == null || mediaBase64.isBlank()) {
            return null;
        }

        String value = mediaBase64.trim();
        int commaIndex = value.indexOf(',');
        if (value.startsWith("data:") && commaIndex > 0) {
            value = value.substring(commaIndex + 1);
        }

        if (value.length() > MAX_BASE64_LENGTH) {
            throw new ApisException(
                    "File too large. Please send a smaller media file.",
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }

        return value;
    }

    private String normalizeMessageContent(String message, MessageType messageType) {
        String normalized = message == null ? "" : message.trim();
        if (!normalized.isBlank()) {
            return normalized;
        }

        return switch (messageType) {
            case IMAGE -> "[Image]";
            case VIDEO -> "[Video]";
            case AUDIO -> "[Audio]";
            case FILE -> "[File]";
            default -> "";
        };
    }


    private String generateTraceId() {
        return "TRACE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
