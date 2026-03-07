package com.chat.support.dto.response;
import lombok.Data;

import java.util.Date;

@Data
public class ChatMessageResponseDto {
    private Long messageId;
    private Long roomId;
    private Long senderId;
    private String message;
    private Date sentAt;
}
