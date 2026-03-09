package com.chat.support.service;

import com.chat.support.dto.request.ChangePasswordRequestDto;
import com.chat.support.dto.request.UpdateProfileRequestDto;
import com.chat.support.dto.request.UploadProfileImageRequestDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import reactor.core.publisher.Mono;

public interface UserService {
    Mono<ResponseModel<UserDTO>> getMyDetails(User user);

    Mono<ResponseModel<UserDTO>> updateProfile(User user, UpdateProfileRequestDto request);

    Mono<ResponseModel<UserDTO>> uploadProfileImage(User user, UploadProfileImageRequestDto request);

    Mono<ResponseModel<String>> changePassword(User user, ChangePasswordRequestDto request);

    Mono<ResponseModel<String>> deleteAccount(User user);

    Mono<ResponseModel<UserDTO>> updateOnlineStatus(User user, boolean isOnline);
}
