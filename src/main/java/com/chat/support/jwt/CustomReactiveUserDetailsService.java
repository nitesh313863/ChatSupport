package com.chat.support.jwt;

import com.chat.support.entities.User;
import com.chat.support.enumerated.UserStatus;
import com.chat.support.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomReactiveUserDetailsService implements ReactiveUserDetailsService {

    private final UserRepository userRepository;

    @Override
    public Mono<UserDetails> findByUsername(String phone) {

        log.debug("[USER-DETAILS] lookup phone={}", phone);
        return Mono.fromCallable(() ->
                        userRepository.findByPhone(phone)
                                .orElseThrow(() ->
                                        {
                                            log.warn("[USER-DETAILS] user not found phone={}", phone);
                                            return new UsernameNotFoundException(
                                                    "User not found with phone: " + phone
                                            );
                                        }
                                )
                )

                .subscribeOn(Schedulers.boundedElastic())
                .map(this::createUserDetails);
    }

    private UserDetails createUserDetails(User user) {

        List<GrantedAuthority> authorities =
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"));

        boolean enabled = user.getStatus() == UserStatus.ACTIVE;

        return new org.springframework.security.core.userdetails.User(
                user.getPhone(),
                user.getPassword(),
                enabled,   // enabled
                true,      // account non-expired
                true,      // credentials non-expired
                true,      // account non-locked
                authorities
        );
    }
}
