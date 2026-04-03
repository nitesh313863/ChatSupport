package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "signed_pre_keys")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SignedPreKey extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Integer signedPreKeyId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String publicKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String privateKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String signature;

    @Column(nullable = false)
    private boolean isUsed = false;
}
