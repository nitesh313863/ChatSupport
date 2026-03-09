package com.chat.support.service;

import com.chat.support.dto.response.ChatListDto;
import com.chat.support.dto.response.ChatListResponseDto;
import com.chat.support.dto.response.MessageResponseDto;
import com.chat.support.dto.response.PageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.User;
import reactor.core.publisher.Mono;

import java.util.List;

public interface ChatService {

    Mono<ResponseModel<List<MessageResponseDto>>> getRoomMessages(Long roomId);

    Mono<ResponseModel<PageResponseDto<MessageResponseDto>>> getRoomMessagesPaginated(
            Long roomId,
            int page,
            int size,
            String sort
    );

    Long getOrCreatePrivateRoom(Long id, Long userId);

    public List<ChatListResponseDto> getMyChats(User user);

    Mono<ResponseModel<Object>> markRoomAsRead(Long roomId, User user);

    void markPendingMessagesDelivered(Long userId);

    void pushUnreadCountsSnapshot(Long userId);

    void evictMessageCache(Long roomId);

    //  Mono<ResponseModel<List<ChatListDto>>> getMyChats(User user);
}
