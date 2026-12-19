package com.folio.repository;

import com.folio.model.Document;
import com.folio.model.NoteVisibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Document> findByOwnerIdAndVisibilityOrderByCreatedAtDesc(Long ownerId, NoteVisibility visibility);
}
