package com.chat.support.entities.e2ee;

import com.chat.support.entities.User;
import com.chat.support.entities.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

@Entity
@Table(
    name = "user_identity_keys",
    uniqueConstraints = @UniqueConstraint(columnNames = "user_id")
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false)
public class UserIdentityKey extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String publicKey;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String privateKey;

    @Column(nullable = false)
    private Integer registrationId;
}
