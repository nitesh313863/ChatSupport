package com.chat.support.repo;

import com.chat.support.entities.ChatRoom;
import com.chat.support.entities.Message;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByRoomIdOrderByCreateDateTimeAsc(Long roomId);
    Optional<Message> findTopByRoomOrderByCreateDateTimeDesc(ChatRoom room);
}
