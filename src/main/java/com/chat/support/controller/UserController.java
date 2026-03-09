package com.chat.support.controller;


import com.chat.support.dto.request.ChangePasswordRequestDto;
import com.chat.support.dto.request.UpdateProfileRequestDto;
import com.chat.support.dto.request.UploadProfileImageRequestDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.service.UserService;
import com.chat.support.util.AuthUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("api/user")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "User Management", description = "APIs for user profile management")
public class UserController {

    private final UserService userService;

    @GetMapping("/get/my/details")
    @Operation(summary = "Get Current User Details", description = "Fetches the authenticated user's profile details")
    public Mono<ResponseModel<UserDTO>> getMyDetails(ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] GET /api/user/get/my/details userId={}", user.getId());
                    return userService.getMyDetails(user);
                });
    }

    @PutMapping("/update/profile")
    @Operation(summary = "Update User Profile", description = "Updates user profile information including name, email, bio, address, gender, and date of birth")
    public Mono<ResponseModel<UserDTO>> updateProfile(
            @RequestBody UpdateProfileRequestDto request,
            ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] PUT /api/user/update/profile userId={}", user.getId());
                    return userService.updateProfile(user, request);
                });
    }

    @PutMapping("/upload/profile/image")
    @Operation(summary = "Upload Profile Image", description = "Uploads user profile image as base64 encoded string")
    public Mono<ResponseModel<UserDTO>> uploadProfileImage(
            @RequestBody UploadProfileImageRequestDto request,
            ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] PUT /api/user/upload/profile/image userId={}", user.getId());
                    return userService.uploadProfileImage(user, request);
                });
    }

    @PutMapping("/change/password")
    @Operation(summary = "Change Password", description = "Changes the authenticated user's password")
    public Mono<ResponseModel<String>> changePassword(
            @RequestBody ChangePasswordRequestDto request,
            ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] PUT /api/user/change/password userId={}", user.getId());
                    return userService.changePassword(user, request);
                });
    }

    @DeleteMapping("/delete/account")
    @Operation(summary = "Delete Account", description = "Soft deletes the authenticated user's account")
    public Mono<ResponseModel<String>> deleteAccount(ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] DELETE /api/user/delete/account userId={}", user.getId());
                    return userService.deleteAccount(user);
                });
    }

    @PutMapping("/update/status")
    @Operation(summary = "Update Online Status", description = "Updates the user's online/offline status")
    public Mono<ResponseModel<UserDTO>> updateOnlineStatus(
            @RequestParam boolean isOnline,
            ServerWebExchange exchange)
    {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[API] PUT /api/user/update/status userId={}, isOnline={}", user.getId(), isOnline);
                    return userService.updateOnlineStatus(user, isOnline);
                });
    }
}
