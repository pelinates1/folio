package com.folio.repository;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NoteRepository extends JpaRepository<Note, Long> {

    List<Note> findByVisibilityAndArchivedFalseOrderByCreatedAtDesc(NoteVisibility visibility);

    List<Note> findByOwnerIdAndArchivedFalseOrderByCreatedAtDesc(Long ownerId);

    List<Note> findByOwnerIdAndArchivedTrueOrderByUpdatedAtDesc(Long ownerId);

    List<Note> findByOwnerIdAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(Long ownerId, NoteVisibility visibility);

    List<Note> findByGroupIdInAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(List<Long> groupIds, NoteVisibility visibility);
}
