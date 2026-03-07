package com.chat.support.service;

import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import reactor.core.publisher.Mono;

public interface UserService {
    Mono<ResponseModel<UserDTO>> getMyDetails(User user);
}
