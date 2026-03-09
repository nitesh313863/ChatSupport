package com.chat.support.controller;

import com.chat.support.dto.response.ChatListResponseDto;
import com.chat.support.dto.response.MessageResponseDto;
import com.chat.support.dto.response.PageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.service.ChatService;
import com.chat.support.util.AuthUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat/rooms")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Chat Rooms", description = "APIs for managing chat rooms and messages")
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/{roomId}/messages")
    @Operation(summary = "Get all messages in a room", description = "Fetches all messages for a given room ID")
    public Mono<ResponseModel<List<MessageResponseDto>>> getMessages(
            @PathVariable Long roomId) {

        log.info("[API] GET /api/chat/rooms/{}/messages", roomId);
        return chatService.getRoomMessages(roomId);
    }

    @GetMapping("/{roomId}/messages/paginated")
    @Operation(
            summary = "Get paginated messages in a room",
            description = "Fetches messages with pagination support. Default: page=0, size=20, sort=ASC"
    )
    public Mono<ResponseModel<PageResponseDto<MessageResponseDto>>> getMessagesPaginated(
            @Parameter(description = "Room ID", example = "1")
            @PathVariable Long roomId,
            @Parameter(description = "Page number (0-indexed)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Number of messages per page", example = "20")
            @RequestParam(defaultValue = "20") int size,
                @Parameter(description = "Sort direction: ASC (oldest first) or DESC (newest first)", example = "ASC")
            @RequestParam(defaultValue = "ASC") String sort
    ) {
        log.info("[API] GET /api/chat/rooms/{}/messages/paginated page={} size={} sort={}", roomId, page, size, sort);
        return chatService.getRoomMessagesPaginated(roomId, page, size, sort);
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
                .flatMap(user -> Mono.fromCallable(() -> ResponseModel.success(
                                "Chats fetched successfully",
                                chatService.getMyChats(user)
                        ))
                        .subscribeOn(Schedulers.boundedElastic())
                );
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
