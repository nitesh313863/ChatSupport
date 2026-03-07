package com.chat.support.controller;


import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.service.UserService;
import com.chat.support.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("api/user")
@RequiredArgsConstructor
@Slf4j
public class UserController {

    private final UserService userService;

    @GetMapping("/get/my/details")
    public Mono<ResponseModel<UserDTO>> getMyDetails(ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] GET /api/user/get/my/details userId={}", user.getId());
                    return userService.getMyDetails(user);
                });
    }
}
