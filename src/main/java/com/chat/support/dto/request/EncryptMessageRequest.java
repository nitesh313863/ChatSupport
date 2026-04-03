package com.chat.support.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EncryptMessageRequest {
    private Long senderId;
    private Long recipientId;
    private String message;
    private Integer preKeyId;
}
