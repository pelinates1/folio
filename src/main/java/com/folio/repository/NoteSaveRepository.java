package com.folio.repository;

import com.folio.model.NoteSave;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NoteSaveRepository extends JpaRepository<NoteSave, Long> {

    Optional<NoteSave> findByNoteIdAndUserId(Long noteId, Long userId);

    long countByNoteId(Long noteId);

    List<NoteSave> findByUserIdOrderByCreatedAtDesc(Long userId);

    void deleteByNoteId(Long noteId);
}
