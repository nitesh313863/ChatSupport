package com.chat.support.service;

import com.chat.support.dto.request.RegisterRequestDto;
import com.chat.support.dto.response.LoginRequestDto;
import com.chat.support.dto.response.LoginResponseDto;
import com.chat.support.dto.response.ResponseModel;
import reactor.core.publisher.Mono;

public interface AuthService {

    Mono<ResponseModel<Object>> register(RegisterRequestDto request);

    Mono<ResponseModel<LoginResponseDto>> login(LoginRequestDto request);
}
