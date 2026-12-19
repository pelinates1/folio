package com.folio.repository;

import com.folio.model.DocumentShare;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentShareRepository extends JpaRepository<DocumentShare, Long> {

    List<DocumentShare> findByRecipientIdOrderBySharedAtDesc(Long recipientId);

    List<DocumentShare> findByDocumentIdOrderBySharedAtDesc(Long documentId);

    Optional<DocumentShare> findByDocumentIdAndRecipientId(Long documentId, Long recipientId);

    boolean existsByDocumentIdAndRecipientId(Long documentId, Long recipientId);

    void deleteByDocumentId(Long documentId);
}
