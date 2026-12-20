package com.folio.controller;

import com.folio.model.Document;
import com.folio.model.FollowStatus;
import com.folio.model.Note;
import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.DocumentService;
import com.folio.service.FollowService;
import com.folio.service.MessageService;
import com.folio.service.NoteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Controller
public class FollowController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final UserRepository userRepository;
    private final FollowService followService;
    private final NoteService noteService;
    private final DocumentService documentService;
    private final MessageService messageService;

    public FollowController(
            UserRepository userRepository,
            FollowService followService,
            NoteService noteService,
            DocumentService documentService,
            MessageService messageService
    ) {
        this.userRepository = userRepository;
        this.followService = followService;
        this.noteService = noteService;
        this.documentService = documentService;
        this.messageService = messageService;
    }

    @GetMapping("/users/{username}")
    public String viewUserProfile(@PathVariable String username, Authentication authentication, HttpServletRequest request, Model model) {
        User viewer = requireUser(authentication);
        User target = userRepository.findByUsernameLower(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı."));

        boolean isOwnProfile = Objects.equals(viewer.getId(), target.getId());
        String backUrl = resolveProfileBackUrl(request, target.getUsername());
        model.addAttribute("backUrl", backUrl);
        FollowStatus followStatus = followService.getFollowStatusMap(viewer).get(target.getId());
        boolean canSeeNotes = isOwnProfile || !target.isPrivateAccount() || followStatus == FollowStatus.ACCEPTED;
        List<Note> visibleNotes = isOwnProfile
                ? noteService.getMyNotes(target, "all", "")
                : (canSeeNotes ? noteService.getVisibleProfileNotes(target, viewer) : List.of());
        List<Document> visibleDocuments = isOwnProfile
                ? documentService.getMyDocuments(target, "")
                : documentService.getVisibleProfileDocuments(target, viewer);

        Map<Long, String> docDates = new HashMap<>();
        Map<Long, String> docExts = new HashMap<>();
        for (Document d : visibleDocuments) {
            docDates.put(d.getId(), d.getCreatedAt() != null ? DATE_FORMATTER.format(d.getCreatedAt()) : "");
            String fn = d.getOriginalFilename();
            if (fn != null && fn.contains(".")) {
                String ext = fn.substring(fn.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
                docExts.put(d.getId(), ext.length() > 4 ? ext.substring(0, 4) : ext);
            } else {
                docExts.put(d.getId(), "BELGE");
            }
        }

        model.addAttribute("username", viewer.getUsername());
        model.addAttribute("displayName", viewer.getDisplayName());
        model.addAttribute("userInitial", viewer.getDisplayInitial());
        model.addAttribute("isPrivateAccount", viewer.isPrivateAccount());
        model.addAttribute("pendingCount", followService.getPendingRequestsFor(viewer).size());
        model.addAttribute("unreadMessageCount", messageService.countUnreadMessages(viewer));
        if (viewer.getAvatarFilename() != null && !viewer.getAvatarFilename().isBlank()) {
            model.addAttribute("avatarUrl", "/profile/avatar/" + viewer.getUsername());
        }

        model.addAttribute("targetUser", target);
        model.addAttribute("targetInitial", target.getDisplayInitial());
        if (target.getAvatarFilename() != null && !target.getAvatarFilename().isBlank()) {
            model.addAttribute("targetAvatarUrl", "/profile/avatar/" + target.getUsername());
        }
        if (target.getCreatedAt() != null) {
            model.addAttribute("targetJoinedDate", DATE_FORMATTER.format(target.getCreatedAt()));
        }
        model.addAttribute("isOwnProfile", isOwnProfile);
        model.addAttribute("followStatus", followStatus != null ? followStatus.name() : "NONE");
        model.addAttribute("canSeeNotes", canSeeNotes);
        model.addAttribute("notes", visibleNotes);
        model.addAttribute("publicDocuments", visibleDocuments);
        model.addAttribute("docDateByDocId", docDates);
        model.addAttribute("docExtByDocId", docExts);
        model.addAttribute("followerCount", followService.countFollowers(target.getId()));
        model.addAttribute("followingCount", followService.countFollowing(target.getId()));

        return "user-profile";
    }

    @PostMapping("/users/{username}/follow")
    public String followUser(
            @PathVariable String username,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard?tab=discover") String redirectTo,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User follower = requireUser(authentication);
            User target = userRepository.findByUsernameLower(username.trim().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            followService.followOrRequest(follower, target);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:" + safeRedirect(redirectTo);
    }

    @PostMapping("/users/{username}/unfollow")
    public String unfollowUser(
            @PathVariable String username,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard?tab=discover") String redirectTo,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User follower = requireUser(authentication);
            User target = userRepository.findByUsernameLower(username.trim().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            followService.unfollowOrCancel(follower, target);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:" + safeRedirect(redirectTo);
    }

    @PostMapping("/follow-requests/{id}/accept")
    public String acceptRequest(@PathVariable Long id, Authentication authentication, RedirectAttributes redirectAttributes) {
        try {
            followService.acceptRequest(id, requireUser(authentication));
            redirectAttributes.addFlashAttribute("flashSuccess", "Takip isteği onaylandı.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=requests";
    }

    @PostMapping("/follow-requests/{id}/reject")
    public String rejectRequest(@PathVariable Long id, Authentication authentication, RedirectAttributes redirectAttributes) {
        try {
            followService.rejectRequest(id, requireUser(authentication));
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=requests";
    }

    private String resolveProfileBackUrl(HttpServletRequest request, String targetUsername) {
        HttpSession session = request.getSession(true);
        String selfPath = "/users/" + targetUsername;
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getPath();
                if (path != null && path.startsWith("/") && !path.equalsIgnoreCase(selfPath) && !path.startsWith("/login") && !path.startsWith("/register")) {
                    String candidate = uri.getRawQuery() != null && !uri.getRawQuery().isBlank()
                            ? path + "?" + uri.getRawQuery()
                            : path;
                    session.setAttribute("folio_profile_return_url", candidate);
                    return candidate;
                }
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed Referer header
            }
        }
        Object saved = session.getAttribute("folio_profile_return_url");
        if (saved instanceof String s && s.startsWith("/") && !s.equalsIgnoreCase(selfPath)) {
            return s;
        }
        return "/dashboard?tab=discover";
    }

    private User requireUser(Authentication authentication) {
        return userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
    }

    private String safeRedirect(String path) {
        return (path != null && path.startsWith("/")) ? path : "/dashboard?tab=discover";
    }
}
