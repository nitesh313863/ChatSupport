package com.chat.support.service;

import com.chat.support.dto.request.SendPrivateMessageRequestDto;
import com.chat.support.dto.response.ChatMessageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.User;
import reactor.core.publisher.Mono;

public interface PrivateChatService {

    Mono<ResponseModel<Object>> sendPrivateMessage(
            SendPrivateMessageRequestDto req,
            User sender
    );
}
