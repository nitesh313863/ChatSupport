package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import com.chat.support.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
@Slf4j
public class UserServiceImp implements UserService {

    @Override
    public Mono<ResponseModel<UserDTO>> getMyDetails(User user) {

        return Mono.fromCallable(() -> {

                    log.info("[GET-MY-DETAILS] userId={}", user.getId());

                    UserDTO userDTO = UserDTO.builder()
                            .id(user.getId())
                            .name(user.getName())
                            .phone(user.getPhone())
                            .status(user.getStatus())
                            .lastSeen(user.getLastSeen())
                            .build();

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
}
