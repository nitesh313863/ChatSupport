package com.chat.support.entities;

import com.chat.support.entities.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Where;

@Entity
@Table(
        name = "media",
        indexes = {
                @Index(name = "idx_media_message_id", columnList = "message_id")
        }
)
@Where(clause = "is_deleted = false")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Media extends Auditable<String> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @Column(columnDefinition = "TEXT")
    private String fileUrl;

    private String fileType;

    private String fileName;

    private Long fileSize;
}
