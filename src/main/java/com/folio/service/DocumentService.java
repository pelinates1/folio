package com.folio.service;

import com.folio.model.Document;
import com.folio.model.DocumentShare;
import com.folio.model.Message;
import com.folio.model.NoteVisibility;
import com.folio.model.User;
import com.folio.repository.DocumentRepository;
import com.folio.repository.DocumentShareRepository;
import com.folio.repository.MessageRepository;
import com.folio.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentShareRepository documentShareRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final FollowService followService;
    private final FileStorageService fileStorageService;

    public DocumentService(
            DocumentRepository documentRepository,
            DocumentShareRepository documentShareRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            FollowService followService,
            FileStorageService fileStorageService
    ) {
        this.documentRepository = documentRepository;
        this.documentShareRepository = documentShareRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.followService = followService;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public Document uploadDocument(
            User owner,
            String title,
            String category,
            String description,
            NoteVisibility visibility,
            MultipartFile file
    ) {
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > 150) {
            throw new IllegalArgumentException("Belge adı 1-150 karakter olmalıdır.");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Lütfen bir belge dosyası seçin.");
        }
        String cleanCategory = (category == null || category.isBlank()) ? "Genel Belge" : category.trim();
        NoteVisibility resolvedVis = (visibility == NoteVisibility.PUBLIC) ? NoteVisibility.PUBLIC : NoteVisibility.PRIVATE;

        FileStorageService.StoredFile stored = fileStorageService.storeNoteAttachment(file);

        Document doc = new Document();
        doc.setOwner(owner);
        doc.setTitle(cleanTitle);
        doc.setCategory(cleanCategory);
        doc.setDescription(description == null ? "" : description.trim());
        doc.setVisibility(resolvedVis);
        doc.setOriginalFilename(stored.originalName());
        doc.setStoredFilename(stored.storedName());
        doc.setFileSize(file.getSize());
        return documentRepository.save(doc);
    }

    @Transactional
    public DocumentShare shareWithUser(Long documentId, User sender, String recipientUsername, String message) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Belge bulunamadı."));
        if (!Objects.equals(doc.getOwner().getId(), sender.getId())) {
            throw new SecurityException("Yalnızca kendi belgelerinizi gönderebilirsiniz.");
        }

        String raw = recipientUsername == null ? "" : recipientUsername.trim();
        if (raw.startsWith("@")) {
            raw = raw.substring(1);
        }
        String canonical = raw.toLowerCase(Locale.ROOT);
        User recipient = userRepository.findByUsernameLower(canonical)
                .orElseThrow(() -> new IllegalArgumentException("Belirtilen kullanıcı bulunamadı."));

        if (Objects.equals(recipient.getId(), sender.getId())) {
            throw new IllegalArgumentException("Belgeyi kendinize gönderemezsiniz.");
        }

        String cleanMsg = message == null ? "" : message.trim();
        DocumentShare savedShare = documentShareRepository.findByDocumentIdAndRecipientId(doc.getId(), recipient.getId())
                .map(existing -> {
                    existing.setMessage(cleanMsg);
                    return documentShareRepository.save(existing);
                })
                .orElseGet(() -> documentShareRepository.save(new DocumentShare(doc, sender, recipient, cleanMsg)));
        messageRepository.save(new Message(sender, recipient, cleanMsg, doc));
        return savedShare;
    }

    @Transactional
    public void toggleVisibility(Long documentId, User actor) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Belge bulunamadı."));
        if (!Objects.equals(doc.getOwner().getId(), actor.getId())) {
            throw new SecurityException("Bu belgenin paylaşım ayarını değiştirme yetkiniz yok.");
        }
        doc.setVisibility(doc.getVisibility() == NoteVisibility.PUBLIC ? NoteVisibility.PRIVATE : NoteVisibility.PUBLIC);
        documentRepository.save(doc);
    }

    @Transactional
    public void deleteDocument(Long documentId, User actor) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Belge bulunamadı."));
        if (!Objects.equals(doc.getOwner().getId(), actor.getId())) {
            throw new SecurityException("Bu belgeyi silme yetkiniz yok.");
        }
        String storedName = doc.getStoredFilename();
        messageRepository.deleteByDocumentId(doc.getId());
        documentShareRepository.deleteByDocumentId(doc.getId());
        documentRepository.delete(doc);
        fileStorageService.deleteQuietly(storedName);
    }

    @Transactional(readOnly = true)
    public Document getAuthorizedDocument(Long documentId, User viewer) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Belge bulunamadı."));
        if (!canViewDocument(doc, viewer)) {
            throw new SecurityException("Bu belgeye erişim yetkiniz yok.");
        }
        return doc;
    }

    @Transactional(readOnly = true)
    public boolean canViewDocument(Document doc, User viewer) {
        if (doc == null || viewer == null || doc.getOwner() == null) {
            return false;
        }
        if (Objects.equals(doc.getOwner().getId(), viewer.getId())) {
            return true;
        }
        if (documentShareRepository.existsByDocumentIdAndRecipientId(doc.getId(), viewer.getId())) {
            return true;
        }
        if (doc.getVisibility() == NoteVisibility.PUBLIC) {
            return !doc.getOwner().isPrivateAccount()
                    || followService.isAcceptedFollower(viewer.getId(), doc.getOwner().getId());
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<Document> getMyDocuments(User owner, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return documentRepository.findByOwnerIdOrderByCreatedAtDesc(owner.getId()).stream()
                .filter(d -> matchesQuery(d, q))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentShare> getReceivedDocuments(User recipient, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return documentShareRepository.findByRecipientIdOrderBySharedAtDesc(recipient.getId()).stream()
                .filter(s -> q.isEmpty()
                        || matchesQuery(s.getDocument(), q)
                        || s.getSender().getUsernameLower().contains(q.startsWith("@") ? q.substring(1) : q))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Document> getPublicDocumentsForUser(User owner) {
        return documentRepository.findByOwnerIdAndVisibilityOrderByCreatedAtDesc(owner.getId(), NoteVisibility.PUBLIC);
    }

    @Transactional(readOnly = true)
    public List<Document> getVisibleProfileDocuments(User profileOwner, User viewer) {
        if (Objects.equals(profileOwner.getId(), viewer.getId())) {
            return documentRepository.findByOwnerIdOrderByCreatedAtDesc(profileOwner.getId());
        }
        boolean canSee = !profileOwner.isPrivateAccount()
                || followService.isAcceptedFollower(viewer.getId(), profileOwner.getId());
        if (!canSee) {
            return List.of();
        }
        return documentRepository.findByOwnerIdAndVisibilityOrderByCreatedAtDesc(
                profileOwner.getId(), NoteVisibility.PUBLIC
        );
    }

    @Transactional(readOnly = true)
    public List<DocumentShare> getSharesForDocument(Long documentId) {
        return documentShareRepository.findByDocumentIdOrderBySharedAtDesc(documentId);
    }

    private boolean matchesQuery(Document d, String q) {
        if (q.isEmpty()) return true;
        return contains(d.getTitle(), q)
                || contains(d.getCategory(), q)
                || contains(d.getDescription(), q)
                || contains(d.getOriginalFilename(), q);
    }

    private boolean contains(String text, String q) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(q);
    }
}
