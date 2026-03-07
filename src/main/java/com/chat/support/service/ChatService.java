package com.chat.support.service;

import com.chat.support.dto.response.ChatListDto;
import com.chat.support.dto.response.ChatListResponseDto;
import com.chat.support.dto.response.MessageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.User;
import reactor.core.publisher.Mono;

import java.util.List;

public interface ChatService {

    Mono<ResponseModel<List<MessageResponseDto>>> getRoomMessages(Long roomId);

    Long getOrCreatePrivateRoom(Long id, Long userId);

    public List<ChatListResponseDto> getMyChats(User user);

    Mono<ResponseModel<Object>> markRoomAsRead(Long roomId, User user);

    void markPendingMessagesDelivered(Long userId);

    void pushUnreadCountsSnapshot(Long userId);

    //  Mono<ResponseModel<List<ChatListDto>>> getMyChats(User user);
}
