package com.folio.service;

import com.folio.model.Note;
import com.folio.model.NoteLike;
import com.folio.model.NoteSave;
import com.folio.model.User;
import com.folio.repository.NoteLikeRepository;
import com.folio.repository.NoteSaveRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class NoteInteractionService {

    private final NoteLikeRepository noteLikeRepository;
    private final NoteSaveRepository noteSaveRepository;
    private final NoteService noteService;

    public NoteInteractionService(
            NoteLikeRepository noteLikeRepository,
            NoteSaveRepository noteSaveRepository,
            NoteService noteService
    ) {
        this.noteLikeRepository = noteLikeRepository;
        this.noteSaveRepository = noteSaveRepository;
        this.noteService = noteService;
    }

    @Transactional
    public boolean toggleLike(Long noteId, User user) {
        Note note = noteService.getAuthorizedNote(noteId, user);
        Optional<NoteLike> existing = noteLikeRepository.findByNoteIdAndUserId(note.getId(), user.getId());
        if (existing.isPresent()) {
            noteLikeRepository.delete(existing.get());
            return false;
        }
        noteLikeRepository.save(new NoteLike(note, user));
        return true;
    }

    @Transactional
    public boolean toggleSave(Long noteId, User user) {
        Note note = noteService.getAuthorizedNote(noteId, user);
        Optional<NoteSave> existing = noteSaveRepository.findByNoteIdAndUserId(note.getId(), user.getId());
        if (existing.isPresent()) {
            noteSaveRepository.delete(existing.get());
            return false;
        }
        noteSaveRepository.save(new NoteSave(note, user));
        return true;
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> getLikeCounts(List<Note> notes) {
        Map<Long, Long> counts = new HashMap<>();
        for (Note n : notes) {
            counts.put(n.getId(), noteLikeRepository.countByNoteId(n.getId()));
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> getSaveCounts(List<Note> notes) {
        Map<Long, Long> counts = new HashMap<>();
        for (Note n : notes) {
            counts.put(n.getId(), noteSaveRepository.countByNoteId(n.getId()));
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public Set<Long> getLikedNoteIds(User user) {
        return noteLikeRepository.findByUserId(user.getId()).stream()
                .map(nl -> nl.getNote().getId())
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public Set<Long> getSavedNoteIds(User user) {
        return noteSaveRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(ns -> ns.getNote().getId())
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<Note> getLikedNotes(User user, String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return noteLikeRepository.findByUserId(user.getId()).stream()
                .sorted((a, b) -> {
                    if (a.getCreatedAt() == null || b.getCreatedAt() == null) return 0;
                    return b.getCreatedAt().compareTo(a.getCreatedAt());
                })
                .map(NoteLike::getNote)
                .filter(n -> !n.isArchived())
                .filter(n -> noteService.canUserView(n, user))
                .filter(n -> matchesQuery(n, q))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Note> getSavedNotes(User user, String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return noteSaveRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(NoteSave::getNote)
                .filter(n -> !n.isArchived())
                .filter(n -> noteService.canUserView(n, user))
                .filter(n -> matchesQuery(n, q))
                .toList();
    }

    private boolean matchesQuery(Note n, String q) {
        if (q.isEmpty()) return true;
        String title = n.getTitle() == null ? "" : n.getTitle().toLowerCase();
        String cat = n.getCategory() == null ? "" : n.getCategory().toLowerCase();
        String tags = n.getTags() == null ? "" : n.getTags().toLowerCase();
        String owner = n.getOwner().getUsernameLower();
        return title.contains(q) || cat.contains(q) || tags.contains(q)
                || owner.contains(q.startsWith("@") ? q.substring(1) : q);
    }
}
