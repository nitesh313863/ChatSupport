package com.chat.support.controller;

import com.chat.support.dto.request.AddContactRequestDto;
import com.chat.support.dto.request.BlockUserRequestDto;
import com.chat.support.dto.response.ContactResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import com.chat.support.entities.UserContact;
import com.chat.support.service.ContactService;
import com.chat.support.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("api/contacts")
@RequiredArgsConstructor
@Slf4j
public class ContactController {

    private final ContactService contactService;

    @PostMapping("/add")
    public Mono<ResponseModel<Object>> addContact(
            @RequestBody AddContactRequestDto req,
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] POST /api/contacts/add userId={}", user.getId());
                    return contactService.addContact(req, user);
                });
    }

    @GetMapping
    public Mono<ResponseModel<List<ContactResponseDto>>> getMyContacts(
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] GET /api/contacts userId={}", user.getId());
                    return contactService.getMyContacts(user);
                });
    }

    @GetMapping("/my/block/user")
    public Mono<ResponseModel<List<UserDTO>>> getMyBlockUser(
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] GET /api/contacts/my/block/user userId={}", user.getId());
                    return contactService.getMyBlockUser(user);
                });
    }

    @PostMapping("/block")
    public Mono<ResponseModel<Object>> blockUser(
            @RequestBody BlockUserRequestDto req,
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] POST /api/contacts/block userId={}", user.getId());
                    return contactService.blockUser(req, user);
                });
    }

    @DeleteMapping("/unblock/{userId}")
    public Mono<ResponseModel<Object>> unblockUser(
            @PathVariable Long userId,
            ServerWebExchange exchange) {

        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] DELETE /api/contacts/unblock/{} userId={}", userId, user.getId());
                    return contactService.unblockUser(userId, user);
                });
    }
}
