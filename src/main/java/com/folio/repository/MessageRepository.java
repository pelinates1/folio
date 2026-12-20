package com.folio.repository;

import com.folio.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("""
            SELECT m FROM Message m
            WHERE (m.sender.id = :u1 AND m.recipient.id = :u2)
               OR (m.sender.id = :u2 AND m.recipient.id = :u1)
            ORDER BY m.createdAt ASC, m.id ASC
            """)
    List<Message> findConversation(@Param("u1") Long userId1, @Param("u2") Long userId2);

    @Query("""
            SELECT m FROM Message m
            WHERE m.sender.id = :uid OR m.recipient.id = :uid
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    List<Message> findAllForUser(@Param("uid") Long userId);

    void deleteByDocumentId(Long documentId);

    long countByRecipientIdAndReadByRecipientFalse(Long recipientId);

    long countBySenderIdAndRecipientIdAndReadByRecipientFalse(Long senderId, Long recipientId);

    List<Message> findBySenderIdAndRecipientIdAndReadByRecipientFalse(Long senderId, Long recipientId);
}
