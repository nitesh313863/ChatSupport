package com.chat.support.dto.request;

import lombok.Data;

@Data
public class SendPrivateMessageRequestDto {
    private Long roomId;
    private String message;
    private String messageType;
    private String mediaBase64;
    private String fileName;
    private String mimeType;
}
