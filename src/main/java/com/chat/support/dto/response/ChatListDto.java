package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Date;

@Data
@AllArgsConstructor
public class ChatListDto {

    private Long roomId;
    private Long userId;        // opposite user
    private String name;        // opposite user name
    private String lastMessage;
    private Date lastMessageTime;
}
