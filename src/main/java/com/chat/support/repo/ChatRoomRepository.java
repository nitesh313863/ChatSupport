package com.chat.support.repo;

import com.chat.support.entities.ChatRoom;
import com.chat.support.enumerated.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    @Query("""
        select cr from ChatRoom cr
        join ChatRoomMember m1 on m1.room = cr
        join ChatRoomMember m2 on m2.room = cr
        where cr.type = :type
        and m1.user.id = :user1
        and m2.user.id = :user2
    """)
    Optional<ChatRoom> findPrivateRoom(
            RoomType type,
            Long user1,
            Long user2
    );

}
