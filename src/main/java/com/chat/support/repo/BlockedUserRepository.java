package com.chat.support.repo;

import com.chat.support.entities.BlockedUser;
import com.chat.support.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, Long> {

    Optional<BlockedUser> findByUserAndBlockedUser(User user, User blockedUser);

    List<BlockedUser> findAllByUser(User user);


}
