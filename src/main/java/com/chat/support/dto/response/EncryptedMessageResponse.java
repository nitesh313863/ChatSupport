package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EncryptedMessageResponse {
    private String encryptedMessage;
    private Integer preKeyId;
    private String messageType;
}
