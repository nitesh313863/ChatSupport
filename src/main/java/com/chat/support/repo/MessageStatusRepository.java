package com.chat.support.repo;

import com.chat.support.entities.ChatRoom;
import com.chat.support.entities.Message;
import com.chat.support.entities.MessageStatus;
import com.chat.support.entities.User;
import com.chat.support.enumerated.DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageStatusRepository extends JpaRepository<MessageStatus, Long> {
    @Query("""
    SELECT COUNT(ms)
    FROM MessageStatus ms
    WHERE ms.user.id = :userId
      AND ms.message.room.id = :roomId
      AND ms.message.sender.id <> :userId
      AND ms.status IN ('SENT', 'DELIVERED')
""")
    long countUnread(@Param("userId") Long userId,
                     @Param("roomId") Long roomId);

    List<MessageStatus> findByMessage_RoomAndUserAndStatusNot(ChatRoom room, User user, DeliveryStatus deliveryStatus);

    @Query("""
    SELECT ms
    FROM MessageStatus ms
    JOIN FETCH ms.message m
    JOIN FETCH m.sender
    WHERE m.room = :room
      AND ms.user = :user
      AND m.sender <> :user
      AND ms.status IN :statuses
    """)
    List<MessageStatus> findByMessageRoomUserStatusesWithSender(
            @Param("room") ChatRoom room,
            @Param("user") User user,
            @Param("statuses") List<DeliveryStatus> statuses);

    @Query("""
    SELECT ms
    FROM MessageStatus ms
    JOIN FETCH ms.message m
    JOIN FETCH m.sender
    JOIN FETCH m.room
    WHERE ms.user.id = :userId
      AND ms.status = :deliveryStatus
    ORDER BY m.createDateTime ASC
    """)
    List<MessageStatus> findPendingStatusesForUser(
            @Param("userId") Long userId,
            @Param("deliveryStatus") DeliveryStatus deliveryStatus
    );


    @Query("""
        SELECT ms
        FROM MessageStatus ms
        WHERE ms.message = :message
          AND ms.user.id <> :senderId
    """)
    MessageStatus findReceiverStatus(
            @Param("message") Message message,
            @Param("senderId") Long senderId
    );
}
