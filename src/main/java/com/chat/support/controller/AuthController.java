package com.chat.support.controller;

import com.chat.support.dto.request.RegisterRequestDto;
import com.chat.support.dto.response.LoginRequestDto;
import com.chat.support.dto.response.LoginResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@Slf4j
@RestController
@RequestMapping("api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Mono<ResponseModel<Object>> register(@RequestBody RegisterRequestDto request) {
        log.info("[API] /auth/register");
        return authService.register(request);
    }

    @PostMapping("/login")
    public Mono<ResponseModel<LoginResponseDto>> login(@RequestBody LoginRequestDto request) {
        log.info("[API] /auth/login");
        return authService.login(request);
    }
}
