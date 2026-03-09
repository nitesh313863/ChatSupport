package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatListResponseDto {
    private Long roomId;
    private String name;
    private Long otherUserId;
    private String lastMessage;
    private Instant lastMessageTime;
    private long unreadCount;
    private String profileImage;
}
