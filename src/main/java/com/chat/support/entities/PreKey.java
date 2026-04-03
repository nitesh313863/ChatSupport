package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

@Entity
@Table(name = "pre_keys", indexes = @Index(name = "idx_prekey_user", columnList = "user_id"))
@Where(clause = "is_used = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreKey extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Integer preKeyId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String publicKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String privateKey;

    @Column(nullable = false)
    private boolean isUsed = false;
}
