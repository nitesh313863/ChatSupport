package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import com.chat.support.enumerated.DeliveryStatus;
import com.chat.support.enumerated.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

import java.util.Date;

@Entity
@Table(
        name = "message_status",
        uniqueConstraints = @UniqueConstraint(columnNames = {"message_id", "user_id"})
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageStatus extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    private DeliveryStatus status;
}
