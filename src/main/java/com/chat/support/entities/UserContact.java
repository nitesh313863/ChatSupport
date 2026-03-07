package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import com.chat.support.enumerated.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

import java.util.Date;

@Entity
@Table(
        name = "user_contact",
        uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "contact_id"})
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserContact extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;      // jisne save kiya

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id", nullable = false)
    private User contact;    // jisko save kiya
}
