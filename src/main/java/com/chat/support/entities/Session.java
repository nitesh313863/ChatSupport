package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "e2ee_sessions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "recipient_id"})
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Session extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Long recipientId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String sessionData;

    @Column(nullable = false)
    private Integer currentPreKeyId;

    @Column(nullable = false)
    private Integer currentSignedPreKeyId;
}
