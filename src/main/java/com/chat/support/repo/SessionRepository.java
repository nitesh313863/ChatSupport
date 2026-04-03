package com.chat.support.repo;

import com.chat.support.entities.Session;
import com.chat.support.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {

    Optional<Session> findByUserAndRecipientId(User user, Long recipientId);

    List<Session> findByUser(User user);

    List<Session> findByRecipientId(Long recipientId);

    void deleteByUserAndRecipientId(User user, Long recipientId);
}
