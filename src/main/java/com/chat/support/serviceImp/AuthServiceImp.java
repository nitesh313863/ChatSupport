package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.request.RegisterRequestDto;
import com.chat.support.dto.response.LoginRequestDto;
import com.chat.support.dto.response.LoginResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.User;
import com.chat.support.enumerated.UserStatus;
import com.chat.support.exception.ApisException;
import com.chat.support.jwt.JwtUtil;
import com.chat.support.repo.UserRepository;
import com.chat.support.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImp implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    public Mono<ResponseModel<Object>> register(RegisterRequestDto req) {

        return Mono.fromCallable(() -> {
                    log.info("[REGISTER] phone={}", req.getPhone());

                    userRepository.findByPhone(req.getPhone())
                            .ifPresent(user -> {
                                log.warn("[REGISTER] User already exists phone={}", req.getPhone());
                                throw new ApisException(
                                        "User already exists with this phone number",
                                        ApplicationConstant.CONFLICT
                                );
                            });

                    User user = new User();
                    user.setName(req.getName());
                    user.setPhone(req.getPhone());
                    user.setPassword(passwordEncoder.encode(req.getPassword()));
                    user.setStatus(UserStatus.ACTIVE);

                    userRepository.save(user);

                    log.info("[REGISTER] Success phone={}", req.getPhone());

                    return new ResponseModel<>(
                            "User registered successfully",
                            ApplicationConstant.SUCCESS_CODE,
                            ApplicationConstant.SUCCESS,
                            true,
                            "REGISTERED"
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<ResponseModel<LoginResponseDto>> login(LoginRequestDto req) {

        return Mono.fromCallable(() -> {
                    log.info("[LOGIN] phone={}", req.getPhone());

                    User user = userRepository.findByPhone(req.getPhone())
                            .orElseThrow(() -> {
                                log.warn("[LOGIN] Invalid phone {}", req.getPhone());
                                return new ApisException(
                                        "Invalid phone or password",
                                        ApplicationConstant.USER_UNAUTHORIZED
                                );
                            });

                    if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
                        log.warn("[LOGIN] Invalid password phone={}", req.getPhone());
                        throw new ApisException(
                                "Invalid phone or password",
                                ApplicationConstant.USER_UNAUTHORIZED
                        );
                    }

                    if (user.getStatus() != UserStatus.ACTIVE) {
                        log.warn("[LOGIN] User inactive phone={}", req.getPhone());
                        throw new ApisException(
                                "User account is not active",
                                ApplicationConstant.FORBIDDEN_CODE
                        );
                    }

                    String token = jwtUtil.generateToken(user, "WEB");

                    log.info("[LOGIN] Success phone={}", req.getPhone());

                    LoginResponseDto dto=new LoginResponseDto();
                    dto.setName(user.getName());
                    dto.setUserId(user.getId());
                    dto.setPhone(user.getPhone());

                    dto.setToken(token);

                    return new ResponseModel<>(
                            "Login successful",
                            ApplicationConstant.SUCCESS_CODE,
                            ApplicationConstant.SUCCESS,
                            true,
                            dto
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }
}
