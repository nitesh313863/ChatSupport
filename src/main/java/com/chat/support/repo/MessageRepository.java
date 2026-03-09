package com.chat.support.repo;

import com.chat.support.entities.ChatRoom;
import com.chat.support.entities.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByRoomIdOrderByCreateDateTimeAsc(Long roomId);
    Optional<Message> findTopByRoomOrderByCreateDateTimeDesc(ChatRoom room);

    // ✅ Pagination support - Fetch messages in descending order (newest first)
    @Query("SELECT m FROM Message m WHERE m.room.id = :roomId ORDER BY m.createDateTime DESC")
    Page<Message> findByRoomIdOrderByCreateDateTimeDesc(@Param("roomId") Long roomId, Pageable pageable);

    // ✅ Pagination support - Fetch messages in ascending order (oldest first) for chat history
    @Query("SELECT m FROM Message m WHERE m.room.id = :roomId ORDER BY m.createDateTime ASC")
    Page<Message> findByRoomIdOrderByCreateDateTimeAsc(@Param("roomId") Long roomId, Pageable pageable);

    // ✅ Count messages for a room
    @Query("SELECT COUNT(m) FROM Message m WHERE m.room.id = :roomId")
    long countByRoomId(@Param("roomId") Long roomId);
}
