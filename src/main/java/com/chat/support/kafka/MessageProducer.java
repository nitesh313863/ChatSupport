package com.chat.support.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class MessageProducer {

    private final KafkaTemplate<String, ChatMessagePayload> kafkaTemplate;

    public void sendPrivateMessage(
            Long roomId,
            Long senderId,
            Long receiverId,
            String message,
            String messageType,
            String mediaBase64,
            String fileName,
            String mimeType
    ) {

        ChatMessagePayload payload = ChatMessagePayload.builder()
                .roomId(roomId)
                .senderId(senderId)
                .receiverId(receiverId)
                .message(message)
                .messageType(messageType)
                .mediaBase64(mediaBase64)
                .fileName(fileName)
                .mimeType(mimeType)
                .sentAt(Instant.now())
                .build();

        log.info(
                "[KAFKA-PRIVATE-MSG-SEND] roomId={} senderId={} receiverId={} type={}",
                roomId, senderId, receiverId, messageType
        );

        String messageKey = roomId != null ? String.valueOf(roomId) : String.valueOf(senderId);
        kafkaTemplate.send("chat-messages", messageKey, payload);
    }
}
