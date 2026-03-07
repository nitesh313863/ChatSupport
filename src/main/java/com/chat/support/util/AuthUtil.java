package com.chat.support.util;

import com.chat.support.entities.User;
import com.chat.support.exception.ApisException;
import com.chat.support.constant.ApplicationConstant;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public class AuthUtil {

    public static Mono<User> currentUser(ServerWebExchange exchange) {

        User user = (User) exchange.getAttribute("AUTH_USER");

        if (user == null) {
            return Mono.error(new ApisException(
                    "Unauthorized",
                    ApplicationConstant.USER_UNAUTHORIZED
            ));
        }
        return Mono.just(user);
    }
}
