package com.chat.support.repo;

import com.chat.support.entities.ChatRoom;
import com.chat.support.entities.ChatRoomMember;
import com.chat.support.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ChatRoomMemberRepository extends JpaRepository<ChatRoomMember, Long> {

    @Query("""
    SELECT m.room
    FROM ChatRoomMember m
    WHERE m.user.id IN (:u1, :u2)
    GROUP BY m.room
    HAVING COUNT(m.room) = 2
    """)
    Optional<ChatRoom> findPrivateRoom(Long u1, Long u2);

    Optional<ChatRoomMember> findByRoomAndUser(ChatRoom room, User sender);

    List<ChatRoomMember> findAllByRoom(ChatRoom room);

    List<ChatRoomMember> findByUser(User user);

    List<ChatRoomMember> findByRoom(ChatRoom room);

    @Query("""
    SELECT m
    FROM ChatRoomMember m
    JOIN FETCH m.user
    WHERE m.room = :room
    """)
    List<ChatRoomMember> findByRoomWithUser(ChatRoom room);

    List<ChatRoomMember> findAllByUser(User user);

    @Query("""
    SELECT m
    FROM ChatRoomMember m
    JOIN FETCH m.room
    WHERE m.user = :user
    """)
    List<ChatRoomMember> findAllByUserWithRoom(User user);

    @Query("""
    SELECT m
    FROM ChatRoomMember m
    JOIN FETCH m.user
    WHERE m.room.id = :roomId
    """)
    List<ChatRoomMember> findAllByRoomId(Long roomId);

    @Query("""
    SELECT m.room.id
    FROM ChatRoomMember m
    WHERE m.user.id = :userId
    """)
    List<Long> findRoomIdsByUserId(Long userId);
}
