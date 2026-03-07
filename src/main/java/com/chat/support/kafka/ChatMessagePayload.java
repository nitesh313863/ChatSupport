package com.chat.support.kafka;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@Builder
@NoArgsConstructor
public class ChatMessagePayload {
    private Long roomId;
    private Long senderId;
    private Long receiverId;
    private String message;
    private String messageType;
    private String mediaBase64;
    private String fileName;
    private String mimeType;
    private Instant sentAt;
}
