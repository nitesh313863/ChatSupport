package com.chat.support.repo;

import com.chat.support.entities.User;
import com.chat.support.entities.UserContact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public interface UserContactRepository extends JpaRepository<UserContact, Long> {

    Optional<UserContact> findByOwnerAndContact(User owner, User contact);

    List<UserContact> findAllByOwner(User owner);


    @Query("""
        select uc
        from UserContact uc
        join fetch uc.contact c
        where uc.owner = :owner
    """)
    List<UserContact> findAllByOwnerWithContact(@Param("owner") User owner);
}
