package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import com.chat.support.enumerated.MessageType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

@Entity
@Table(
        name = "messages",
        indexes = {
                @Index(name = "idx_room_id", columnList = "room_id"),
                @Index(name = "idx_created_time", columnList = "create_date_time"),
                @Index(name = "idx_msg_room_created", columnList = "room_id,create_date_time"),
                @Index(name = "idx_msg_room_sender", columnList = "room_id,sender_id")
        }
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Message extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    private MessageType type; // TEXT / IMAGE / FILE

    // E2EE Fields
    @Column(columnDefinition = "TEXT")
    private String encryptedContent;

    @Column
    private Integer preKeyId;

    @Column
    private Integer sessionVersion;
}
