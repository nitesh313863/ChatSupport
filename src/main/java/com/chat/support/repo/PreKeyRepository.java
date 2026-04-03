package com.chat.support.repo;

import com.chat.support.entities.PreKey;
import com.chat.support.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface PreKeyRepository extends JpaRepository<PreKey, Long> {

    List<PreKey> findByUser(User user);

    Optional<PreKey> findByUserAndPreKeyId(User user, Integer preKeyId);

    List<PreKey> findByUserAndIsUsedFalse(User user);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE PreKey p SET p.isUsed = true WHERE p.user = :user AND p.preKeyId = :preKeyId")
    void markAsUsed(@Param("user") User user, @Param("preKeyId") Integer preKeyId);

    long countByUserAndIsUsedFalse(User user);
}
