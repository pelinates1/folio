package com.folio.service;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import com.folio.model.StudyGroup;
import com.folio.model.User;
import com.folio.repository.NoteLikeRepository;
import com.folio.repository.NoteRepository;
import com.folio.repository.NoteSaveRepository;
import com.folio.repository.StudyGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class NoteService {

    private final NoteRepository noteRepository;
    private final NoteLikeRepository noteLikeRepository;
    private final NoteSaveRepository noteSaveRepository;
    private final StudyGroupRepository studyGroupRepository;
    private final GroupService groupService;
    private final FollowService followService;
    private final FileStorageService fileStorageService;
    private final NoteAccessPolicy noteAccessPolicy;

    public NoteService(
            NoteRepository noteRepository,
            NoteLikeRepository noteLikeRepository,
            NoteSaveRepository noteSaveRepository,
            StudyGroupRepository studyGroupRepository,
            GroupService groupService,
            FollowService followService,
            FileStorageService fileStorageService,
            NoteAccessPolicy noteAccessPolicy
    ) {
        this.noteRepository = noteRepository;
        this.noteLikeRepository = noteLikeRepository;
        this.noteSaveRepository = noteSaveRepository;
        this.studyGroupRepository = studyGroupRepository;
        this.groupService = groupService;
        this.followService = followService;
        this.fileStorageService = fileStorageService;
        this.noteAccessPolicy = noteAccessPolicy;
    }

    @Transactional
    public Note createNote(
            User owner,
            String title,
            String category,
            String content,
            String tags,
            NoteVisibility visibility,
            Long groupId,
            MultipartFile attachment
    ) {
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > 150) {
            throw new IllegalArgumentException("Not başlığı 1-150 karakter olmalıdır.");
        }
        String cleanContent = content == null ? "" : content.trim();
        if (cleanContent.isEmpty()) {
            throw new IllegalArgumentException("Not içeriği boş olamaz.");
        }
        String cleanCategory = (category == null || category.isBlank()) ? "Genel" : category.trim();
        NoteVisibility resolvedVisibility = visibility == null ? NoteVisibility.PRIVATE : visibility;

        StudyGroup targetGroup = null;
        if (resolvedVisibility == NoteVisibility.GROUP) {
            if (groupId == null) {
                throw new IllegalArgumentException("Grup içi paylaşım için bir çalışma grubu seçmelisiniz.");
            }
            if (!groupService.isMember(groupId, owner.getId())) {
                throw new IllegalArgumentException("Yalnızca üyesi olduğunuz gruplarda not paylaşabilirsiniz.");
            }
            targetGroup = studyGroupRepository.findById(groupId)
                    .orElseThrow(() -> new IllegalArgumentException("Seçilen çalışma grubu bulunamadı."));
        }

        Note note = new Note();
        note.setTitle(cleanTitle);
        note.setCategory(cleanCategory);
        note.setContent(cleanContent);
        note.setTags(normalizeTags(tags));
        note.setVisibility(resolvedVisibility);
        note.setOwner(owner);
        note.setGroup(targetGroup);

        if (attachment != null && !attachment.isEmpty()) {
            FileStorageService.StoredFile stored = fileStorageService.storeNoteAttachment(attachment);
            note.setAttachmentName(stored.originalName());
            note.setAttachmentStoredName(stored.storedName());
        }

        return noteRepository.save(note);
    }

    @Transactional
    public boolean updateNote(
            Long noteId,
            User actor,
            String title,
            String category,
            String content,
            String tags,
            NoteVisibility visibility,
            Long groupId,
            MultipartFile attachment
    ) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Not bulunamadı."));
        if (!noteAccessPolicy.canModify(note, actor)) {
            throw new SecurityException("Bu notu düzenleme yetkiniz yok.");
        }

        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > 150) {
            throw new IllegalArgumentException("Not başlığı 1-150 karakter olmalıdır.");
        }
        String cleanContent = content == null ? "" : content.trim();
        if (cleanContent.isEmpty()) {
            throw new IllegalArgumentException("Not içeriği boş olamaz.");
        }
        String cleanCategory = (category == null || category.isBlank()) ? "Genel" : category.trim();
        String cleanTags = normalizeTags(tags);
        NoteVisibility resolvedVisibility = visibility == null ? NoteVisibility.PRIVATE : visibility;

        StudyGroup targetGroup = null;
        if (resolvedVisibility == NoteVisibility.GROUP) {
            if (groupId == null) {
                throw new IllegalArgumentException("Grup içi paylaşım için bir çalışma grubu seçmelisiniz.");
            }
            if (!groupService.isMember(groupId, actor.getId())) {
                throw new IllegalArgumentException("Yalnızca üyesi olduğunuz gruplarda not paylaşabilirsiniz.");
            }
            targetGroup = studyGroupRepository.findById(groupId)
                    .orElseThrow(() -> new IllegalArgumentException("Seçilen çalışma grubu bulunamadı."));
        }

        boolean hasNewAttachment = attachment != null && !attachment.isEmpty();
        Long oldGroupId = note.getGroup() != null ? note.getGroup().getId() : null;
        Long newGroupId = targetGroup != null ? targetGroup.getId() : null;

        boolean changed = !java.util.Objects.equals(note.getTitle(), cleanTitle)
                || !java.util.Objects.equals(note.getCategory(), cleanCategory)
                || !java.util.Objects.equals(note.getContent(), cleanContent)
                || !java.util.Objects.equals(note.getTags() == null ? "" : note.getTags(), cleanTags)
                || note.getVisibility() != resolvedVisibility
                || !java.util.Objects.equals(oldGroupId, newGroupId)
                || hasNewAttachment;

        if (!changed) {
            return false;
        }

        note.setTitle(cleanTitle);
        note.setCategory(cleanCategory);
        note.setContent(cleanContent);
        note.setTags(cleanTags);
        note.setVisibility(resolvedVisibility);
        note.setGroup(targetGroup);

        if (hasNewAttachment) {
            String oldFile = note.getAttachmentStoredName();
            FileStorageService.StoredFile stored = fileStorageService.storeNoteAttachment(attachment);
            note.setAttachmentName(stored.originalName());
            note.setAttachmentStoredName(stored.storedName());
            fileStorageService.deleteQuietly(oldFile);
        }

        noteRepository.save(note);
        return true;
    }

    @Transactional
    public void toggleArchive(Long noteId, User actor) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Not bulunamadı."));
        if (!noteAccessPolicy.canModify(note, actor)) {
            throw new SecurityException("Bu not üzerinde işlem yapma yetkiniz yok.");
        }
        note.setArchived(!note.isArchived());
        noteRepository.save(note);
    }

    @Transactional
    public void deleteNote(Long noteId, User actor) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Not bulunamadı."));
        if (!noteAccessPolicy.canModify(note, actor)) {
            throw new SecurityException("Bu notu silme yetkiniz yok.");
        }
        String storedFile = note.getAttachmentStoredName();
        noteLikeRepository.deleteByNoteId(note.getId());
        noteSaveRepository.deleteByNoteId(note.getId());
        noteRepository.delete(note);
        fileStorageService.deleteQuietly(storedFile);
    }

    @Transactional(readOnly = true)
    public Note getAuthorizedNote(Long noteId, User viewer) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("Not bulunamadı."));
        if (!canUserView(note, viewer)) {
            throw new SecurityException("Bu nota erişim yetkiniz yok.");
        }
        return note;
    }

    @Transactional(readOnly = true)
    public boolean canUserView(Note note, User viewer) {
        boolean isMember = note.getGroup() != null && groupService.isMember(note.getGroup().getId(), viewer.getId());
        boolean isFollower = followService.isAcceptedFollower(viewer.getId(), note.getOwner().getId());
        return noteAccessPolicy.canView(note, viewer, isMember, isFollower);
    }

    @Transactional(readOnly = true)
    public List<Note> getDiscoverNotes(User viewer, String query) {
        Set<Long> followingIds = followService.getAcceptedFollowingIds(viewer);
        return noteRepository.findByVisibilityAndArchivedFalseOrderByCreatedAtDesc(NoteVisibility.PUBLIC)
                .stream()
                .filter(note -> !note.getOwner().getId().equals(viewer.getId()))
                .filter(note -> noteAccessPolicy.canView(
                        note, viewer, false, followingIds.contains(note.getOwner().getId())
                ))
                .filter(note -> matchesQuery(note, query))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Note> getFollowingNotes(User viewer, String query) {
        Set<Long> followingIds = followService.getAcceptedFollowingIds(viewer);
        if (followingIds.isEmpty()) {
            return List.of();
        }
        return noteRepository.findByVisibilityAndArchivedFalseOrderByCreatedAtDesc(NoteVisibility.PUBLIC)
                .stream()
                .filter(note -> followingIds.contains(note.getOwner().getId()))
                .filter(note -> matchesQuery(note, query))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Note> getMyNotes(User owner, String tab, String query) {
        List<Note> notes = switch (tab) {
            case "private" -> noteRepository.findByOwnerIdAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(
                    owner.getId(), NoteVisibility.PRIVATE
            );
            case "public" -> noteRepository.findByOwnerIdAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(
                    owner.getId(), NoteVisibility.PUBLIC
            );
            case "archive" -> noteRepository.findByOwnerIdAndArchivedTrueOrderByUpdatedAtDesc(owner.getId());
            case "documents" -> noteRepository.findByOwnerIdAndArchivedFalseOrderByCreatedAtDesc(owner.getId())
                    .stream()
                    .filter(n -> n.getAttachmentName() != null && !n.getAttachmentName().isBlank())
                    .toList();
            default -> noteRepository.findByOwnerIdAndArchivedFalseOrderByCreatedAtDesc(owner.getId());
        };
        return notes.stream().filter(note -> matchesQuery(note, query)).toList();
    }

    @Transactional(readOnly = true)
    public List<Note> getGroupFeedNotes(User member, String query) {
        List<Long> groupIds = groupService.getGroupsForUser(member).stream().map(StudyGroup::getId).toList();
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return noteRepository.findByGroupIdInAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(groupIds, NoteVisibility.GROUP)
                .stream()
                .filter(note -> matchesQuery(note, query))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Note> getVisibleProfileNotes(User profileOwner, User viewer) {
        boolean isFollower = followService.isAcceptedFollower(viewer.getId(), profileOwner.getId());
        return noteRepository.findByOwnerIdAndVisibilityAndArchivedFalseOrderByCreatedAtDesc(
                        profileOwner.getId(), NoteVisibility.PUBLIC
                )
                .stream()
                .filter(note -> noteAccessPolicy.canView(note, viewer, false, isFollower))
                .toList();
    }

    private boolean matchesQuery(Note note, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        if (needle.startsWith("@")) {
            String userNeedle = needle.substring(1);
            return note.getOwner().getUsernameLower().contains(userNeedle);
        }
        return containsIgnoreCase(note.getTitle(), needle)
                || containsIgnoreCase(note.getCategory(), needle)
                || containsIgnoreCase(note.getTags(), needle)
                || containsIgnoreCase(note.getContent(), needle)
                || note.getOwner().getUsernameLower().contains(needle);
    }

    private String normalizeTags(String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return "";
        }
        java.util.Set<String> normalized = new java.util.LinkedHashSet<>();
        for (String token : rawTags.trim().split("[\\s,]+")) {
            String cleaned = token.replaceAll("^#+", "").trim();
            if (!cleaned.isEmpty()) {
                normalized.add("#" + cleaned);
            }
        }
        return String.join(" ", normalized);
    }

    private boolean containsIgnoreCase(String text, String needle) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(needle);
    }
}
