package com.folio.controller;

import com.folio.model.Document;
import com.folio.model.DocumentShare;
import com.folio.model.FollowStatus;
import com.folio.model.GroupMember;
import com.folio.model.Message;
import com.folio.model.Note;
import com.folio.model.StudyGroup;
import com.folio.model.User;
import com.folio.model.UserFollow;
import com.folio.repository.UserRepository;
import com.folio.service.DocumentService;
import com.folio.service.FollowService;
import com.folio.service.GroupService;
import com.folio.service.MessageService;
import com.folio.service.NoteInteractionService;
import com.folio.service.NoteService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Controller
public class DashboardController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM HH:mm");
    private static final Set<String> VALID_TABS = Set.of(
            "discover", "following", "people", "all", "private", "group", "public", "documents", "messages", "liked", "groups", "archive", "requests", "saved"
    );
    private static final Set<String> VALID_SORTS = Set.of("newest", "oldest", "likes", "saves", "members", "name");

    private final UserRepository userRepository;
    private final NoteService noteService;
    private final NoteInteractionService noteInteractionService;
    private final DocumentService documentService;
    private final MessageService messageService;
    private final GroupService groupService;
    private final FollowService followService;

    public DashboardController(
            UserRepository userRepository,
            NoteService noteService,
            NoteInteractionService noteInteractionService,
            DocumentService documentService,
            MessageService messageService,
            GroupService groupService,
            FollowService followService
    ) {
        this.userRepository = userRepository;
        this.noteService = noteService;
        this.noteInteractionService = noteInteractionService;
        this.documentService = documentService;
        this.messageService = messageService;
        this.groupService = groupService;
        this.followService = followService;
    }

    @GetMapping("/dashboard")
    public String dashboard(
            @RequestParam(value = "tab", defaultValue = "discover") String tab,
            @RequestParam(value = "q", defaultValue = "") String query,
            @RequestParam(value = "cat", defaultValue = "") String category,
            @RequestParam(value = "sort", defaultValue = "newest") String sort,
            @RequestParam(value = "peer", defaultValue = "") String peerUsername,
            Authentication authentication,
            Model model
    ) {
        String username = authentication.getName();
        User currentUser = userRepository.findByUsernameLower(username.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalStateException("Oturum kullanıcısı bulunamadı."));

        String activeTab = VALID_TABS.contains(tab) ? tab : "discover";
        String trimmedQuery = query.trim();
        String activeCategory = category.trim();
        String activeSort = VALID_SORTS.contains(sort) ? sort : "newest";

        List<StudyGroup> userGroups = groupService.getGroupsForUser(currentUser);
        List<UserFollow> pendingRequests = followService.getPendingRequestsFor(currentUser);
        Map<Long, FollowStatus> followMap = followService.getFollowStatusMap(currentUser);

        model.addAttribute("currentUserId", currentUser.getId());
        model.addAttribute("username", currentUser.getUsername());
        model.addAttribute("displayName", currentUser.getDisplayName());
        model.addAttribute("userInitial", currentUser.getDisplayInitial());
        model.addAttribute("isPrivateAccount", currentUser.isPrivateAccount());
        model.addAttribute("activeTab", activeTab);
        model.addAttribute("query", trimmedQuery);
        model.addAttribute("activeCategory", activeCategory);
        model.addAttribute("activeSort", activeSort);
        model.addAttribute("currentUrl", buildCurrentUrl(activeTab, trimmedQuery, activeCategory, activeSort));
        model.addAttribute("sectionTitle", resolveTitle(activeTab));
        model.addAttribute("searchPlaceholder", resolveSearchPlaceholder(activeTab));
        model.addAttribute("userGroups", userGroups);
        model.addAttribute("pendingRequests", pendingRequests);
        model.addAttribute("pendingCount", pendingRequests.size());
        model.addAttribute("followStatusByUserId", toStatusNameMap(followMap));

        if (currentUser.getAvatarFilename() != null && !currentUser.getAvatarFilename().isBlank()) {
            model.addAttribute("avatarUrl", "/profile/avatar/" + currentUser.getUsername());
        }

        if ("groups".equals(activeTab)) {
            Map<Long, List<GroupMember>> membersByGroup = new HashMap<>();
            for (StudyGroup g : userGroups) {
                membersByGroup.put(g.getId(), groupService.getMembers(g.getId()));
            }
            String qLower = trimmedQuery.toLowerCase(Locale.ROOT);
            String qNoAt = qLower.startsWith("@") ? qLower.substring(1) : qLower;
            List<StudyGroup> filteredGroups = new ArrayList<>(userGroups.stream()
                    .filter(g -> {
                        if ("owned".equalsIgnoreCase(activeCategory)) {
                            return Objects.equals(g.getOwner().getId(), currentUser.getId());
                        }
                        if ("member".equalsIgnoreCase(activeCategory)) {
                            return !Objects.equals(g.getOwner().getId(), currentUser.getId());
                        }
                        return true;
                    })
                    .filter(g -> {
                        if (qLower.isEmpty()) return true;
                        if (g.getName() != null && g.getName().toLowerCase(Locale.ROOT).contains(qLower)) return true;
                        if (g.getDescription() != null && g.getDescription().toLowerCase(Locale.ROOT).contains(qLower)) return true;
                        List<GroupMember> ms = membersByGroup.getOrDefault(g.getId(), List.of());
                        return ms.stream().anyMatch(m -> m.getUser().getUsernameLower().contains(qNoAt)
                                || m.getUser().getDisplayName().toLowerCase(Locale.ROOT).contains(qLower));
                    })
                    .toList());

            if ("oldest".equals(activeSort)) {
                filteredGroups.sort(Comparator.comparing(StudyGroup::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())));
            } else if ("members".equals(activeSort)) {
                filteredGroups.sort(Comparator.comparingInt((StudyGroup g) -> membersByGroup.getOrDefault(g.getId(), List.of()).size()).reversed());
            } else if ("name".equals(activeSort)) {
                filteredGroups.sort(Comparator.comparing(StudyGroup::getName, String.CASE_INSENSITIVE_ORDER));
            } else {
                filteredGroups.sort(Comparator.comparing(StudyGroup::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
            }

            List<User> allOtherUsers = userRepository.findAll().stream()
                    .filter(u -> !Objects.equals(u.getId(), currentUser.getId()))
                    .toList();
            Map<Long, List<User>> addableUsersByGroupId = new HashMap<>();
            for (StudyGroup g : filteredGroups) {
                Set<Long> memberIds = membersByGroup.getOrDefault(g.getId(), List.of()).stream()
                        .map(m -> m.getUser().getId())
                        .collect(java.util.stream.Collectors.toSet());
                addableUsersByGroupId.put(g.getId(), allOtherUsers.stream()
                        .filter(u -> !memberIds.contains(u.getId()))
                        .toList());
            }

            model.addAttribute("filteredGroups", filteredGroups);
            model.addAttribute("membersByGroup", membersByGroup);
            model.addAttribute("availableRecipients", allOtherUsers);
            model.addAttribute("addableUsersByGroupId", addableUsersByGroupId);
            model.addAttribute("notes", List.of());
            model.addAttribute("availableCategories", List.of());
        } else if ("documents".equals(activeTab)) {
            List<Document> myDocs = documentService.getMyDocuments(currentUser, trimmedQuery);
            List<DocumentShare> receivedDocs = documentService.getReceivedDocuments(currentUser, trimmedQuery);
            Map<Long, List<DocumentShare>> sharesByDocId = new HashMap<>();
            Map<Long, String> docDates = new HashMap<>();
            Map<Long, String> docExts = new HashMap<>();
            Map<Long, String> docSizes = new HashMap<>();

            for (Document d : myDocs) {
                sharesByDocId.put(d.getId(), documentService.getSharesForDocument(d.getId()));
                docDates.put(d.getId(), d.getCreatedAt() != null ? DATE_FORMATTER.format(d.getCreatedAt()) : "");
                docExts.put(d.getId(), extractExt(d.getOriginalFilename()));
                docSizes.put(d.getId(), formatSize(d.getFileSize()));
            }
            for (DocumentShare s : receivedDocs) {
                Document d = s.getDocument();
                docDates.putIfAbsent(d.getId(), s.getSharedAt() != null ? DATE_FORMATTER.format(s.getSharedAt()) : "");
                docExts.putIfAbsent(d.getId(), extractExt(d.getOriginalFilename()));
                docSizes.putIfAbsent(d.getId(), formatSize(d.getFileSize()));
            }

            List<User> recipients = userRepository.findAll().stream()
                    .filter(u -> !Objects.equals(u.getId(), currentUser.getId()))
                    .toList();

            model.addAttribute("myDocuments", myDocs);
            model.addAttribute("receivedDocuments", receivedDocs);
            model.addAttribute("sharesByDocId", sharesByDocId);
            model.addAttribute("docDateByDocId", docDates);
            model.addAttribute("docExtByDocId", docExts);
            model.addAttribute("docSizeByDocId", docSizes);
            model.addAttribute("availableRecipients", recipients);
            model.addAttribute("notes", List.of());
            model.addAttribute("availableCategories", List.of());
        } else if ("messages".equals(activeTab)) {
            List<MessageService.ConversationSummary> conversations = messageService.getConversations(currentUser);
            User selectedPeer = null;
            String cleanPeer = peerUsername.trim();
            if (cleanPeer.startsWith("@")) {
                cleanPeer = cleanPeer.substring(1);
            }
            if (!cleanPeer.isEmpty()) {
                User candidate = userRepository.findByUsernameLower(cleanPeer.toLowerCase(Locale.ROOT)).orElse(null);
                if (candidate != null && !Objects.equals(candidate.getId(), currentUser.getId())) {
                    selectedPeer = candidate;
                }
            }
            if (selectedPeer == null && !conversations.isEmpty()) {
                selectedPeer = conversations.get(0).peer();
            }

            if (selectedPeer != null) {
                messageService.markConversationAsRead(currentUser, selectedPeer);
            }

            List<Message> chatMessages = selectedPeer != null
                    ? messageService.getConversationWith(currentUser, selectedPeer)
                    : List.of();

            Map<Long, String> msgTimeById = new HashMap<>();
            Map<Long, String> msgExtById = new HashMap<>();
            Map<Long, String> msgSizeById = new HashMap<>();
            Map<Long, String> docExts = new HashMap<>();
            Map<Long, String> docSizes = new HashMap<>();
            for (Message m : chatMessages) {
                msgTimeById.put(m.getId(), m.getCreatedAt() != null ? TIME_FORMATTER.format(m.getCreatedAt()) : "");
                if (m.getDocument() != null) {
                    Document d = m.getDocument();
                    docExts.putIfAbsent(d.getId(), extractExt(d.getOriginalFilename()));
                    docSizes.putIfAbsent(d.getId(), formatSize(d.getFileSize()));
                }
                if (m.getAttachmentStoredName() != null) {
                    msgExtById.put(m.getId(), extractExt(m.getAttachmentName()));
                    msgSizeById.put(m.getId(), formatSize(m.getAttachmentSize() != null ? m.getAttachmentSize() : 0L));
                }
            }

            Map<Long, String> convTimeByPeerId = new HashMap<>();
            Map<Long, Long> unreadByPeerId = new HashMap<>();
            for (MessageService.ConversationSummary c : conversations) {
                convTimeByPeerId.put(c.peer().getId(),
                        c.lastMessage().getCreatedAt() != null ? TIME_FORMATTER.format(c.lastMessage().getCreatedAt()) : "");
                unreadByPeerId.put(c.peer().getId(), messageService.countUnreadFromPeer(c.peer(), currentUser));
            }

            List<User> recipients = userRepository.findAll().stream()
                    .filter(u -> !Objects.equals(u.getId(), currentUser.getId()))
                    .toList();

            model.addAttribute("conversations", conversations);
            model.addAttribute("selectedPeer", selectedPeer);
            model.addAttribute("chatMessages", chatMessages);
            model.addAttribute("msgTimeById", msgTimeById);
            model.addAttribute("msgExtById", msgExtById);
            model.addAttribute("msgSizeById", msgSizeById);
            model.addAttribute("convTimeByPeerId", convTimeByPeerId);
            model.addAttribute("unreadByPeerId", unreadByPeerId);
            model.addAttribute("docExtByDocId", docExts);
            model.addAttribute("docSizeByDocId", docSizes);
            model.addAttribute("myDocuments", documentService.getMyDocuments(currentUser, ""));
            model.addAttribute("availableRecipients", recipients);
            model.addAttribute("notes", List.of());
            model.addAttribute("availableCategories", List.of());
        } else if ("requests".equals(activeTab)) {
            model.addAttribute("notes", List.of());
            model.addAttribute("availableCategories", List.of());
        } else if ("people".equals(activeTab)) {
            String normalizedQ = trimmedQuery.startsWith("@")
                    ? trimmedQuery.substring(1).toLowerCase(Locale.ROOT)
                    : trimmedQuery.toLowerCase(Locale.ROOT);
            List<User> suggestedPeople = userRepository.findAll().stream()
                    .filter(u -> !Objects.equals(u.getId(), currentUser.getId()))
                    .filter(u -> !normalizedQ.isEmpty() || !followMap.containsKey(u.getId()))
                    .filter(u -> normalizedQ.isEmpty()
                            || u.getUsernameLower().contains(normalizedQ)
                            || (u.getFullName() != null && u.getFullName().toLowerCase(Locale.ROOT).contains(normalizedQ)))
                    .toList();
            Map<Long, Integer> publicNoteCounts = new HashMap<>();
            Map<Long, Long> followerCounts = new HashMap<>();
            for (User u : suggestedPeople) {
                publicNoteCounts.put(u.getId(), noteService.getVisibleProfileNotes(u, u).size());
                followerCounts.put(u.getId(), followService.countFollowers(u.getId()));
            }
            model.addAttribute("suggestedPeople", suggestedPeople);
            model.addAttribute("publicNoteCountByUserId", publicNoteCounts);
            model.addAttribute("followerCountByUserId", followerCounts);
            model.addAttribute("notes", List.of());
            model.addAttribute("availableCategories", List.of());
        } else {
            List<Note> rawNotes = loadNotesForTab(currentUser, activeTab, trimmedQuery);

            Set<String> categories = new LinkedHashSet<>();
            for (Note n : rawNotes) {
                if (n.getCategory() != null && !n.getCategory().isBlank()) {
                    categories.add(n.getCategory());
                }
            }
            model.addAttribute("availableCategories", new ArrayList<>(categories));

            List<Note> filteredNotes = rawNotes;
            if (!activeCategory.isEmpty()) {
                filteredNotes = rawNotes.stream()
                        .filter(n -> n.getCategory() != null && n.getCategory().equalsIgnoreCase(activeCategory))
                        .toList();
            }

            Map<Long, Long> likeCounts = noteInteractionService.getLikeCounts(filteredNotes);
            Map<Long, Long> saveCounts = noteInteractionService.getSaveCounts(filteredNotes);
            Set<Long> likedIds = noteInteractionService.getLikedNoteIds(currentUser);
            Set<Long> savedIds = noteInteractionService.getSavedNoteIds(currentUser);

            List<Note> sortedNotes = new ArrayList<>(filteredNotes);
            if ("oldest".equals(activeSort)) {
                sortedNotes.sort(Comparator.comparing(Note::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())));
            } else if ("likes".equals(activeSort)) {
                sortedNotes.sort(Comparator.comparingLong((Note n) -> likeCounts.getOrDefault(n.getId(), 0L)).reversed()
                        .thenComparing(Note::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
            } else if ("saves".equals(activeSort)) {
                sortedNotes.sort(Comparator.comparingLong((Note n) -> saveCounts.getOrDefault(n.getId(), 0L)).reversed()
                        .thenComparing(Note::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
            }

            Map<Long, String> noteDates = new HashMap<>();
            Map<Long, String> fileExts = new HashMap<>();
            for (Note n : sortedNotes) {
                noteDates.put(n.getId(), n.getCreatedAt() != null ? DATE_FORMATTER.format(n.getCreatedAt()) : "");
                if (n.getAttachmentName() != null && n.getAttachmentName().contains(".")) {
                    String ext = n.getAttachmentName().substring(n.getAttachmentName().lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
                    fileExts.put(n.getId(), ext.length() > 4 ? ext.substring(0, 4) : ext);
                } else if (n.getAttachmentName() != null) {
                    fileExts.put(n.getId(), "DOSYA");
                }
            }

            model.addAttribute("notes", sortedNotes);
            model.addAttribute("likeCountByNoteId", likeCounts);
            model.addAttribute("saveCountByNoteId", saveCounts);
            model.addAttribute("likedNoteIds", likedIds);
            model.addAttribute("savedNoteIds", savedIds);
            model.addAttribute("noteDateByNoteId", noteDates);
            model.addAttribute("fileExtByNoteId", fileExts);
        }

        model.addAttribute("unreadMessageCount", messageService.countUnreadMessages(currentUser));
        return "dashboard";
    }

    private List<Note> loadNotesForTab(User user, String tab, String query) {
        return switch (tab) {
            case "discover" -> noteService.getDiscoverNotes(user, query);
            case "following" -> noteService.getFollowingNotes(user, query);
            case "saved" -> noteInteractionService.getSavedNotes(user, query);
            case "liked" -> noteInteractionService.getLikedNotes(user, query);
            case "group" -> noteService.getGroupFeedNotes(user, query);
            case "all", "private", "public", "archive" -> noteService.getMyNotes(user, tab, query);
            default -> List.of();
        };
    }

    private String extractExt(String filename) {
        if (filename != null && filename.contains(".")) {
            String ext = filename.substring(filename.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
            return ext.length() > 4 ? ext.substring(0, 4) : ext;
        }
        return "BELGE";
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        long kb = bytes / 1024;
        if (kb < 1024) return kb + " KB";
        return String.format(Locale.ROOT, "%.1f MB", kb / 1024.0);
    }

    private String buildCurrentUrl(String tab, String query, String cat, String sort) {
        StringBuilder sb = new StringBuilder("/dashboard?tab=").append(tab);
        if (!query.isEmpty()) {
            sb.append("&q=").append(URLEncoder.encode(query, StandardCharsets.UTF_8));
        }
        if (!cat.isEmpty()) {
            sb.append("&cat=").append(URLEncoder.encode(cat, StandardCharsets.UTF_8));
        }
        if (!"newest".equals(sort)) {
            sb.append("&sort=").append(sort);
        }
        return sb.toString();
    }

    private Map<Long, String> toStatusNameMap(Map<Long, FollowStatus> map) {
        Map<Long, String> result = new HashMap<>();
        map.forEach((k, v) -> result.put(k, v.name()));
        return result;
    }

    private String resolveTitle(String tab) {
        return switch (tab) {
            case "following" -> "Takip Edilenler";
            case "people" -> "Takip Edebileceğin Kişiler";
            case "saved" -> "Kaydedilenler";
            case "liked" -> "Beğendiklerim";
            case "documents" -> "Belgelerim";
            case "messages" -> "Mesajlar";
            case "all" -> "Notlarım";
            case "private" -> "Kişisel Notlarım";
            case "group" -> "Grup İçi Paylaşımlar";
            case "public" -> "Herkese Açık Notlarım";
            case "groups" -> "Çalışma Grupları";
            case "archive" -> "Arşiv";
            case "requests" -> "Takip İstekleri";
            default -> "Ana Sayfa";
        };
    }

    private String resolveSearchPlaceholder(String tab) {
        if ("people".equals(tab)) {
            return "@kullanıcıadı ile kişi ara...";
        }
        if ("documents".equals(tab)) {
            return "Belge adı, türü veya dosya adıyla ara...";
        }
        if ("groups".equals(tab)) {
            return "Grup adı, açıklama veya üye ile ara...";
        }
        if ("discover".equals(tab) || "following".equals(tab) || "saved".equals(tab) || "liked".equals(tab)) {
            return "@kullanıcıadı, başlık, kategori veya etiket ile ara...";
        }
        return "Başlık, kategori veya etiket ara...";
    }
}
