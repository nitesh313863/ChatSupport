package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.response.ChatListResponseDto;
import com.chat.support.dto.response.MessageResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.entities.*;
import com.chat.support.enumerated.DeliveryStatus;
import com.chat.support.enumerated.MemberRole;
import com.chat.support.enumerated.RoomType;
import com.chat.support.exception.ApisException;
import com.chat.support.repo.*;
import com.chat.support.service.ChatService;
import com.chat.support.websocket.WebSocketSessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImp implements ChatService {

    private final MessageRepository messageRepository;
    private final ChatRoomRepository roomRepo;
    private final ChatRoomMemberRepository memberRepo;
    private final UserRepository userRepo;
    private final MessageStatusRepository messageStatusRepository;
    private final MediaRepository mediaRepository;
    private final WebSocketSessionManager webSocketSessionManager;
    private final RedisTemplate<String, String> redisTemplate;

    @Override
    public Mono<ResponseModel<List<MessageResponseDto>>> getRoomMessages(Long roomId) {

        return Mono.fromCallable(() -> {

                    log.info("[CHAT-HISTORY] roomId={}", roomId);

                    List<Message> roomMessages = messageRepository.findByRoomIdOrderByCreateDateTimeAsc(roomId);
                    List<Long> messageIds = roomMessages.stream().map(Message::getId).toList();
                    Map<Long, Media> mediaByMessageId = messageIds.isEmpty()
                            ? Collections.emptyMap()
                            : mediaRepository.findByMessageIdIn(messageIds).stream()
                            .collect(Collectors.toMap(
                                    media -> media.getMessage().getId(),
                                    Function.identity(),
                                    (existing, ignored) -> existing
                            ));

                    List<MessageResponseDto> messages =
                            roomMessages
                                    .stream()
                                    .map(message -> mapToDto(message, mediaByMessageId))
                                    .toList();

                    return ResponseModel.success(
                            "Messages fetched successfully",
                            messages
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }


    @Transactional
    public Long getOrCreatePrivateRoom(Long user1, Long user2) {

        log.info("[PRIVATE-ROOM-GET] user1={} user2={}", user1, user2);
        return memberRepo.findPrivateRoom(user1, user2)
                .map(room -> {
                    log.info("[PRIVATE-ROOM-FOUND] roomId={} user1={} user2={}", room.getId(), user1, user2);
                    return room.getId();
                })
                .orElseGet(() -> {

                    ChatRoom room = new ChatRoom();
                    room.setType(RoomType.PRIVATE);
                    roomRepo.save(room);

                    memberRepo.save(new ChatRoomMember(
                            null, room,
                            userRepo.getReferenceById(user1),
                            MemberRole.MEMBER
                    ));

                    memberRepo.save(new ChatRoomMember(
                            null, room,
                            userRepo.getReferenceById(user2),
                            MemberRole.MEMBER
                    ));

                    log.info("[PRIVATE-ROOM-CREATED] roomId={} user1={} user2={}", room.getId(), user1, user2);
                    return room.getId();
                });
    }

    public List<ChatListResponseDto> getMyChats(User user) {

        return memberRepo.findAllByUserWithRoom(user)
                .stream()
                .map(member -> {
                    ChatRoom room = member.getRoom();

                    Message last = messageRepository
                            .findTopByRoomOrderByCreateDateTimeDesc(room)
                            .orElse(null);

                    long unread = messageStatusRepository
                            .countUnread(user.getId(), room.getId());

                    String displayName;
                    Long otherUserId = null;
                    if (room.getType() == RoomType.GROUP) {
                        displayName = room.getName();
                    } else {
                        User otherUser = memberRepo
                                .findByRoomWithUser(room)
                                .stream()
                                .map(ChatRoomMember::getUser)
                                .filter(u -> !u.getId().equals(user.getId()))
                                .findFirst()
                                .orElse(null);
                        displayName = otherUser != null ? otherUser.getName() : "Unknown";
                        otherUserId = otherUser != null ? otherUser.getId() : null;
                    }

                    return new ChatListResponseDto(
                            room.getId(),
                            displayName,
                            otherUserId,
                            last != null ? last.getContent() : null,
                            last != null ? last.getCreateDateTime().toInstant() : null,
                            unread
                    );
                })
                .toList();
    }

    @Override
    public Mono<ResponseModel<Object>> markRoomAsRead(Long roomId, User user) {

        return Mono.fromCallable(() -> {

            long startTime = System.currentTimeMillis();

            log.info("[MARK-READ-START] roomId={} userId={}",
                    roomId, user.getId());

            String activeRoomKey = "active:room:user:" + user.getId();
            String activeRoomId = redisTemplate.opsForValue().get(activeRoomKey);
            if (activeRoomId == null || !String.valueOf(roomId).equals(activeRoomId)) {
                log.info("[MARK-READ-SKIP] roomId={} userId={} activeRoom={}",
                        roomId, user.getId(), activeRoomId);
                return ResponseModel.success(
                        "Room is not active for this user",
                        null
                );
            }

            // 1️⃣ Validate room
            ChatRoom room = roomRepo.findById(roomId)
                    .orElseThrow(() -> {
                        log.warn("[MARK-READ] Room not found | roomId={}", roomId);
                        return new ApisException(
                                "Chat room not found",
                                ApplicationConstant.NOT_FOUND_CODE
                        );
                    });

            log.debug("[MARK-READ] Room validated | roomId={}", roomId);

            // 2️⃣ Validate membership
            memberRepo.findByRoomAndUser(room, user)
                    .orElseThrow(() -> {
                        log.warn("[MARK-READ] User not member | roomId={} userId={}",
                                roomId, user.getId());
                        return new ApisException(
                                "You are not part of this chat",
                                ApplicationConstant.FORBIDDEN_CODE
                        );
                    });

            log.debug("[MARK-READ] Membership validated | roomId={} userId={}",
                    roomId, user.getId());

            // 3️⃣ Fetch unread messages (SENT + DELIVERED) FOR this user
            List<MessageStatus> unreadStatuses =
                    messageStatusRepository.findByMessageRoomUserStatusesWithSender(
                            room,
                            user,
                            List.of(DeliveryStatus.SENT, DeliveryStatus.DELIVERED)
                    );

            log.info("[MARK-READ] Unread messages fetched | count={} roomId={} userId={}",
                    unreadStatuses.size(), roomId, user.getId());

            // 4️⃣ Mark READ + notify sender (✓✓ blue)
            for (MessageStatus ms : unreadStatuses) {

                ms.setStatus(DeliveryStatus.READ);
                messageStatusRepository.save(ms);

                Long senderId = ms.getMessage().getSender().getId();

                log.debug("[MARK-READ] Message marked READ | messageId={} senderId={}",
                        ms.getMessage().getId(), senderId);

                webSocketSessionManager.sendToUser(
                        senderId,
                        """
                        {
                          "type": "READ",
                          "roomId": %d,
                          "messageId": %d,
                          "senderId": %d,
                          "readAt": %d,
                          "messageType": "%s"
                        }
                        """.formatted(
                                roomId,
                                ms.getMessage().getId(),
                                senderId,
                                System.currentTimeMillis(),
                                ms.getMessage().getType().name()
                        )
                );

            }

            long duration = System.currentTimeMillis() - startTime;

            log.info("[MARK-READ-END] roomId={} userId={} updatedCount={} duration={}ms",
                    roomId,
                    user.getId(),
                    unreadStatuses.size(),
                    duration
            );

            sendUnreadCountEvent(user.getId(), roomId);

            return ResponseModel.success(
                    "Messages marked as read",
                    null
            );

        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public void markPendingMessagesDelivered(Long userId) {
        List<MessageStatus> pendingStatuses = messageStatusRepository
                .findPendingStatusesForUser(userId, DeliveryStatus.SENT);

        if (pendingStatuses.isEmpty()) {
            return;
        }

        for (MessageStatus messageStatus : pendingStatuses) {
            Long senderId = messageStatus.getMessage().getSender().getId();
            if (senderId.equals(userId)) {
                continue;
            }

            messageStatus.setStatus(DeliveryStatus.DELIVERED);
            messageStatusRepository.save(messageStatus);

            webSocketSessionManager.sendToUser(
                    senderId,
                    """
                    {
                      "type": "DELIVERED",
                      "roomId": %d,
                      "messageId": %d,
                      "receiverId": %d,
                      "deliveredAt": %d,
                      "messageType": "%s"
                    }
                    """.formatted(
                            messageStatus.getMessage().getRoom().getId(),
                            messageStatus.getMessage().getId(),
                            userId,
                            System.currentTimeMillis(),
                            messageStatus.getMessage().getType().name()
                    )
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void pushUnreadCountsSnapshot(Long userId) {
        List<Long> roomIds = memberRepo.findRoomIdsByUserId(userId);
        for (Long roomId : roomIds) {
            sendUnreadCountEvent(userId, roomId);
        }
    }

    private MessageResponseDto mapToDto(Message m, Map<Long, Media> mediaByMessageId) {

        // receiver ka status nikalo
        MessageStatus receiverStatus =
                messageStatusRepository.findReceiverStatus(
                        m,
                        m.getSender().getId()
                );

        DeliveryStatus status = receiverStatus != null
                ? receiverStatus.getStatus()
                : DeliveryStatus.SENT;
        Media media = mediaByMessageId.get(m.getId());

        return new MessageResponseDto(
                m.getId(),
                m.getRoom().getId(),
                m.getSender().getId(),
                m.getContent(),
                m.getCreateDateTime().toInstant(),
                m.getType().name(),
                status,
                media != null ? media.getFileUrl() : null,
                media != null ? media.getFileType() : null,
                media != null ? media.getFileName() : null
        );
    }

    private void sendUnreadCountEvent(Long userId, Long roomId) {
        long unreadCount = messageStatusRepository.countUnread(userId, roomId);
        webSocketSessionManager.sendToUser(
                userId,
                """
                {
                  "type": "UNREAD_COUNT",
                  "roomId": %d,
                  "unreadCount": %d
                }
                """.formatted(roomId, unreadCount)
        );
    }

}
