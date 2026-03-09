package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.request.ChangePasswordRequestDto;
import com.chat.support.dto.request.UpdateProfileRequestDto;
import com.chat.support.dto.request.UploadProfileImageRequestDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import com.chat.support.exception.ApisException;
import com.chat.support.repo.UserRepository;
import com.chat.support.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Date;

@Service
@Slf4j
public class UserServiceImp implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImp(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Mono<ResponseModel<UserDTO>> getMyDetails(User user) {

        return Mono.fromCallable(() -> {

                    log.info("[GET-MY-DETAILS] userId={}", user.getId());

                    UserDTO userDTO = convertToDTO(user);

                    return new ResponseModel<>(
                            "User details fetched successfully",
                            ApplicationConstant.SUCCESS_CODE,
                            ApplicationConstant.SUCCESS,
                            true,
                            userDTO
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<ResponseModel<UserDTO>> updateProfile(User user, UpdateProfileRequestDto request) {
        return Mono.fromCallable(() -> {

                    log.info("[UPDATE-PROFILE] userId={}", user.getId());

                    if (request.getName() != null && !request.getName().isBlank()) {
                        user.setName(request.getName());
                    }

                    if (request.getEmail() != null && !request.getEmail().isBlank()) {
                        if (userRepository.existsByEmail(request.getEmail()) 
                            && !request.getEmail().equals(user.getEmail())) {
                            throw new ApisException(
                                    "Email already exists",
                                    ApplicationConstant.CONFLICT
                            );
                        }
                        user.setEmail(request.getEmail());
                    }

                    if (request.getBio() != null) {
                        user.setBio(request.getBio());
                    }

                    if (request.getAddress() != null) {
                        user.setAddress(request.getAddress());
                    }

                    if (request.getGender() != null) {
                        user.setGender(request.getGender());
                    }

                    if (request.getDateOfBirth() != null) {
                        user.setDateOfBirth(request.getDateOfBirth());
                    }

                    User updatedUser = userRepository.save(user);

                    UserDTO userDTO = convertToDTO(updatedUser);

                    return new ResponseModel<>(
                            "Profile updated successfully",
                            ApplicationConstant.OK,
                            ApplicationConstant.SUCCESS,
                            true,
                            userDTO
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<ResponseModel<UserDTO>> uploadProfileImage(User user, UploadProfileImageRequestDto request) {
        return Mono.fromCallable(() -> {

                    log.info("[UPLOAD-PROFILE-IMAGE] userId={}", user.getId());

                    if (request.getProfileImage() == null || request.getProfileImage().isBlank()) {
                        throw new ApisException(
                                "Profile image is required",
                                ApplicationConstant.BAD_REQUEST_CODE
                        );
                    }

                    if (!request.getProfileImage().startsWith("data:image/")) {
                        throw new ApisException(
                                "Invalid image format. Please provide a valid base64 encoded image",
                                ApplicationConstant.BAD_REQUEST_CODE
                        );
                    }

                    user.setProfileImage(request.getProfileImage());
                    User updatedUser = userRepository.save(user);

                    UserDTO userDTO = convertToDTO(updatedUser);

                    return new ResponseModel<>(
                            "Profile image uploaded successfully",
                            ApplicationConstant.OK,
                            ApplicationConstant.SUCCESS,
                            true,
                            userDTO
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<ResponseModel<String>> changePassword(User user, ChangePasswordRequestDto request) {
        return Mono.fromCallable(() -> {

                    log.info("[CHANGE-PASSWORD] userId={}", user.getId());

                    if (request.getCurrentPassword() == null || request.getCurrentPassword().isBlank()) {
                        throw new ApisException(
                                "Current password is required",
                                ApplicationConstant.BAD_REQUEST_CODE
                        );
                    }

                    if (request.getNewPassword() == null || request.getNewPassword().isBlank()) {
                        throw new ApisException(
                                "New password is required",
                                ApplicationConstant.BAD_REQUEST_CODE
                        );
                    }

                    if (!request.getNewPassword().equals(request.getConfirmNewPassword())) {
                        throw new ApisException(
                                "New password and confirm password do not match",
                                ApplicationConstant.MISMATCH_PASSWORD_CODE
                        );
                    }

                    if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
                        throw new ApisException(
                                "Current password is incorrect",
                                ApplicationConstant.NOT_VERIFIED
                        );
                    }

                    if (request.getCurrentPassword().equals(request.getNewPassword())) {
                        throw new ApisException(
                                "New password cannot be the same as current password",
                                ApplicationConstant.BAD_REQUEST_CODE
                        );
                    }

                    user.setPassword(passwordEncoder.encode(request.getNewPassword()));
                    userRepository.save(user);

                    ResponseModel<String> response = new ResponseModel<>(
                            "Password changed successfully",
                            ApplicationConstant.OK,
                            ApplicationConstant.SUCCESS,
                            true,
                            "Password changed successfully"
                    );

                    return response;
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<ResponseModel<String>> deleteAccount(User user) {
        return Mono.fromCallable(() -> {

                    log.info("[DELETE-ACCOUNT] userId={}", user.getId());

                    user.setDeleted(true);
                    userRepository.save(user);

                    ResponseModel<String> response = new ResponseModel<>(
                            "Account deleted successfully",
                            ApplicationConstant.OK,
                            ApplicationConstant.SUCCESS,
                            true,
                            "Account deleted successfully"
                    );

                    return response;
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<ResponseModel<UserDTO>> updateOnlineStatus(User user, boolean isOnline) {
        return Mono.fromCallable(() -> {

                    log.info("[UPDATE-ONLINE-STATUS] userId={}, isOnline={}", user.getId(), isOnline);

                    if (isOnline) {
                        user.setLastSeen(new Date());
                    }

                    User updatedUser = userRepository.save(user);
                    UserDTO userDTO = convertToDTO(updatedUser);

                    return new ResponseModel<>(
                            "Online status updated successfully",
                            ApplicationConstant.OK,
                            ApplicationConstant.SUCCESS,
                            true,
                            userDTO
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private UserDTO convertToDTO(User user) {
        return UserDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status(user.getStatus())
                .lastSeen(user.getLastSeen())
                .profileImage(user.getProfileImage())
                .bio(user.getBio())
                .address(user.getAddress())
                .gender(user.getGender())
                .dateOfBirth(user.getDateOfBirth())
                .build();
    }
}
