package com.chat.support.repo;

import com.chat.support.entities.User;
import com.chat.support.entities.e2ee.UserIdentityKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserIdentityKeyRepository extends JpaRepository<UserIdentityKey, Long> {

    Optional<UserIdentityKey> findByUser(User user);

    void deleteByUser(User user);
}
