package com.chat.support.controller;

import com.chat.support.dto.response.ChatListDto;
import com.chat.support.dto.response.ChatListResponseDto;
import com.chat.support.dto.response.MessageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.User;
import com.chat.support.service.ChatService;
import com.chat.support.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat/rooms")
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/{roomId}/messages")
    public Mono<ResponseModel<List<MessageResponseDto>>> getMessages(
            @PathVariable Long roomId) {

        log.info("[API] GET /api/chat/rooms/{}/messages", roomId);
        return chatService.getRoomMessages(roomId);
    }


    @PostMapping("/private")
    public Mono<ResponseModel<Long>> openPrivateRoom(
            @RequestBody Map<String, Long> req,
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .map(user -> {
                    Long otherUserId = req.get("userId");
                    log.info("[API] POST /api/chat/rooms/private userId={} otherUserId={}",
                            user.getId(),
                            otherUserId);
                    return ResponseModel.success(
                            "Room ready",
                            chatService.getOrCreatePrivateRoom(
                                    user.getId(),
                                    otherUserId
                            )
                    );
                });
    }

//    @GetMapping("/get/all")
//    public Mono<ResponseModel<List<ChatListDto>>> myChats(
//            ServerWebExchange exchange
//    ) {
//        return AuthUtil.currentUser(exchange)
//                .flatMap(chatService::getMyChats);
//    }

    @GetMapping("/get/all")
    public Mono<ResponseModel<List<ChatListResponseDto>>> myChats(
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .map(user -> ResponseModel.success(
                        "Chats fetched successfully",
                        chatService.getMyChats(user)
                ));
    }

    @PostMapping("/{roomId}/read")
    public Mono<ResponseModel<Object>> markRoomAsRead(
            @PathVariable Long roomId,
            ServerWebExchange exchange
    ) {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> chatService.markRoomAsRead(roomId, user));
    }




}
