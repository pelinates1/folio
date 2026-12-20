package com.folio.service;

import com.folio.model.Document;
import com.folio.model.Message;
import com.folio.model.User;
import com.folio.repository.DocumentRepository;
import com.folio.repository.DocumentShareRepository;
import com.folio.repository.MessageRepository;
import com.folio.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class MessageService {

    public record ConversationSummary(User peer, Message lastMessage) {}

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final DocumentShareRepository documentShareRepository;
    private final FileStorageService fileStorageService;

    public MessageService(
            MessageRepository messageRepository,
            UserRepository userRepository,
            DocumentRepository documentRepository,
            DocumentShareRepository documentShareRepository,
            FileStorageService fileStorageService
    ) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.documentRepository = documentRepository;
        this.documentShareRepository = documentShareRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public Message sendMessage(User sender, String recipientUsername, String content, Long documentId) {
        return sendMessage(sender, recipientUsername, content, documentId, null);
    }

    @Transactional
    public Message sendMessage(User sender, String recipientUsername, String content, Long documentId, MultipartFile file) {
        String raw = recipientUsername == null ? "" : recipientUsername.trim();
        if (raw.startsWith("@")) {
            raw = raw.substring(1);
        }
        User recipient = userRepository.findByUsernameLower(raw.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Belirtilen kullanıcı bulunamadı."));

        if (Objects.equals(sender.getId(), recipient.getId())) {
            throw new IllegalArgumentException("Kendinize mesaj gönderemezsiniz.");
        }

        String cleanContent = content == null ? "" : content.trim();
        Document attachedDoc = null;
        if (documentId != null) {
            attachedDoc = documentRepository.findById(documentId)
                    .orElseThrow(() -> new IllegalArgumentException("Seçilen belge bulunamadı."));
            if (!Objects.equals(attachedDoc.getOwner().getId(), sender.getId())) {
                throw new SecurityException("Yalnızca kendi yüklediğiniz belgeleri gönderebilirsiniz.");
            }
            if (!documentShareRepository.existsByDocumentIdAndRecipientId(attachedDoc.getId(), recipient.getId())) {
                documentShareRepository.save(new com.folio.model.DocumentShare(attachedDoc, sender, recipient, cleanContent));
            }
        }

        boolean hasFile = file != null && !file.isEmpty();
        if (cleanContent.isEmpty() && attachedDoc == null && !hasFile) {
            throw new IllegalArgumentException("Mesaj yazın veya bir dosya seçin.");
        }

        Message msg = new Message(sender, recipient, cleanContent, attachedDoc);
        if (hasFile) {
            FileStorageService.StoredFile stored = fileStorageService.storeNoteAttachment(file);
            msg.setAttachmentName(stored.originalName());
            msg.setAttachmentStoredName(stored.storedName());
            msg.setAttachmentSize(file.getSize());
        }
        return messageRepository.save(msg);
    }

    @Transactional(readOnly = true)
    public Message getAuthorizedMessage(Long messageId, User viewer) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Mesaj bulunamadı."));
        boolean allowed = Objects.equals(msg.getSender().getId(), viewer.getId())
                || Objects.equals(msg.getRecipient().getId(), viewer.getId());
        if (!allowed) {
            throw new SecurityException("Bu dosyaya erişim yetkiniz yok.");
        }
        return msg;
    }

    @Transactional
    public void recordDocumentShareMessage(User sender, User recipient, Document document, String messageText) {
        String clean = messageText == null ? "" : messageText.trim();
        messageRepository.save(new Message(sender, recipient, clean, document));
    }

    @Transactional(readOnly = true)
    public List<ConversationSummary> getConversations(User currentUser) {
        List<Message> all = messageRepository.findAllForUser(currentUser.getId());
        Map<Long, ConversationSummary> byPeerId = new LinkedHashMap<>();
        for (Message m : all) {
            User peer = Objects.equals(m.getSender().getId(), currentUser.getId()) ? m.getRecipient() : m.getSender();
            byPeerId.putIfAbsent(peer.getId(), new ConversationSummary(peer, m));
        }
        return new ArrayList<>(byPeerId.values());
    }

    @Transactional(readOnly = true)
    public List<Message> getConversationWith(User currentUser, User peer) {
        return messageRepository.findConversation(currentUser.getId(), peer.getId());
    }

    @Transactional(readOnly = true)
    public long countUnreadMessages(User recipient) {
        if (recipient == null || recipient.getId() == null) {
            return 0L;
        }
        return messageRepository.countByRecipientIdAndReadByRecipientFalse(recipient.getId());
    }

    @Transactional(readOnly = true)
    public long countUnreadFromPeer(User sender, User recipient) {
        if (sender == null || recipient == null || sender.getId() == null || recipient.getId() == null) {
            return 0L;
        }
        return messageRepository.countBySenderIdAndRecipientIdAndReadByRecipientFalse(sender.getId(), recipient.getId());
    }

    @Transactional
    public void markConversationAsRead(User currentUser, User peer) {
        if (currentUser == null || peer == null || currentUser.getId() == null || peer.getId() == null) {
            return;
        }
        List<Message> unread = messageRepository.findBySenderIdAndRecipientIdAndReadByRecipientFalse(peer.getId(), currentUser.getId());
        if (unread.isEmpty()) {
            return;
        }
        for (Message m : unread) {
            m.setReadByRecipient(true);
        }
        messageRepository.saveAll(unread);
    }
}
