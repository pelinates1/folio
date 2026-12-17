package com.folio.repository;

import com.folio.model.NoteLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NoteLikeRepository extends JpaRepository<NoteLike, Long> {

    Optional<NoteLike> findByNoteIdAndUserId(Long noteId, Long userId);

    long countByNoteId(Long noteId);

    List<NoteLike> findByUserId(Long userId);

    void deleteByNoteId(Long noteId);
}
