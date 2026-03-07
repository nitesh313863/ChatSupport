package com.chat.support.controller;

import com.chat.support.dto.request.SendPrivateMessageRequestDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.service.PrivateChatService;
import com.chat.support.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/chat/private")
@RequiredArgsConstructor
@Slf4j
public class PrivateChatController {

    private final PrivateChatService privateChatService;

    @PostMapping("/send")
    public Mono<ResponseModel<Object>> sendMessage(
            @RequestBody SendPrivateMessageRequestDto req,
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] POST /api/chat/private/send userId={} roomId={}",
                            user.getId(),
                            req.getRoomId());
                    return privateChatService.sendPrivateMessage(req, user);
                });
    }
}
