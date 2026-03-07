package com.chat.support.dto.response;

import com.chat.support.enumerated.DeliveryStatus;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

@Data
@AllArgsConstructor
public class MessageResponseDto {

    private Long messageId;
    private Long roomId;
    private Long senderId;
    private String content;
    private Instant createdAt;
    private String messageType;
    private DeliveryStatus deliveryStatus;
    private String mediaBase64;
    private String mimeType;
    private String fileName;

}
