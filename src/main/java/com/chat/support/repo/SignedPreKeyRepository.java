package com.chat.support.repo;

import com.chat.support.entities.SignedPreKey;
import com.chat.support.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SignedPreKeyRepository extends JpaRepository<SignedPreKey, Long> {

    List<SignedPreKey> findByUser(User user);

    Optional<SignedPreKey> findByUserAndSignedPreKeyId(User user, Integer signedPreKeyId);

    List<SignedPreKey> findByUserAndIsUsedFalse(User user);

    @Modifying
    @Query("UPDATE SignedPreKey s SET s.isUsed = true WHERE s.user = :user AND s.signedPreKeyId = :signedPreKeyId")
    void markAsUsed(@Param("user") User user, @Param("signedPreKeyId") Integer signedPreKeyId);

    Optional<SignedPreKey> findFirstByUserOrderBySignedPreKeyIdDesc(User user);
}
