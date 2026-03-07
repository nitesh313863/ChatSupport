package com.chat.support.service;

import com.chat.support.dto.request.AddContactRequestDto;
import com.chat.support.dto.request.BlockUserRequestDto;
import com.chat.support.dto.response.ContactResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.User;
import com.chat.support.entities.UserContact;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

public interface ContactService {

    Mono<ResponseModel<Object>> addContact(AddContactRequestDto req, User user);

    Mono<ResponseModel<List<ContactResponseDto>>> getMyContacts(User user);

    Mono<ResponseModel<Object>> blockUser(BlockUserRequestDto req, User user);

    Mono<ResponseModel<Object>> unblockUser(Long userId, User user);

    Mono<ResponseModel<List<UserDTO>>> getMyBlockUser(User currentUser);
}
