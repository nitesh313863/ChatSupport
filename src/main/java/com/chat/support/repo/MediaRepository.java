package com.chat.support.repo;

import com.chat.support.entities.Media;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface MediaRepository extends JpaRepository<Media, Long> {
    Optional<Media> findByMessageId(Long messageId);
    List<Media> findByMessageIdIn(Collection<Long> messageIds);
}

