package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import com.chat.support.enumerated.MemberRole;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Where;

@Entity
@Table(
        name = "chat_room_member",
        uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "user_id"}),
        indexes = {
                @Index(name = "idx_crm_user_id", columnList = "user_id")
        }
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatRoomMember extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    private MemberRole role;
}
