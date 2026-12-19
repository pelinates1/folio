package com.folio.controller;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.FileStorageService;
import com.folio.service.NoteInteractionService;
import com.folio.service.NoteService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Controller
public class NoteController {

    private final NoteService noteService;
    private final NoteInteractionService noteInteractionService;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public NoteController(
            NoteService noteService,
            NoteInteractionService noteInteractionService,
            UserRepository userRepository,
            FileStorageService fileStorageService
    ) {
        this.noteService = noteService;
        this.noteInteractionService = noteInteractionService;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/notes")
    public String createNote(
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "Genel") String category,
            @RequestParam("content") String content,
            @RequestParam(value = "tags", defaultValue = "") String tags,
            @RequestParam(value = "visibility", defaultValue = "PRIVATE") String visibility,
            @RequestParam(value = "groupId", required = false) Long groupId,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            @RequestParam(value = "returnTab", defaultValue = "all") String returnTab,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User currentUser = requireUser(authentication);
            NoteVisibility vis = NoteVisibility.valueOf(visibility.toUpperCase(Locale.ROOT));
            noteService.createNote(currentUser, title, category, content, tags, vis, groupId, attachment);
            redirectAttributes.addFlashAttribute("actionFeedback", "uploaded");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=" + returnTab;
    }

    @PostMapping("/notes/{id}/edit")
    public String editNote(
            @PathVariable Long id,
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "Genel") String category,
            @RequestParam("content") String content,
            @RequestParam(value = "tags", defaultValue = "") String tags,
            @RequestParam(value = "visibility", defaultValue = "PRIVATE") String visibility,
            @RequestParam(value = "groupId", required = false) Long groupId,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            @RequestParam(value = "returnTab", defaultValue = "all") String returnTab,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User currentUser = requireUser(authentication);
            NoteVisibility vis = NoteVisibility.valueOf(visibility.toUpperCase(Locale.ROOT));
            boolean changed = noteService.updateNote(id, currentUser, title, category, content, tags, vis, groupId, attachment);
            if (changed) {
                redirectAttributes.addFlashAttribute("actionFeedback", "updated");
            }
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=" + returnTab;
    }

    @PostMapping("/notes/{id}/archive")
    public String toggleArchive(
            @PathVariable Long id,
            @RequestParam(value = "returnTab", defaultValue = "all") String returnTab,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            noteService.toggleArchive(id, requireUser(authentication));
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=" + returnTab;
    }

    @PostMapping("/notes/{id}/delete")
    public String deleteNote(
            @PathVariable Long id,
            @RequestParam(value = "returnTab", defaultValue = "all") String returnTab,
            @RequestParam(value = "redirectTo", defaultValue = "") String redirectTo,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            noteService.deleteNote(id, requireUser(authentication));
            redirectAttributes.addFlashAttribute("actionFeedback", "deleted");
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        if (redirectTo != null && redirectTo.startsWith("/")) {
            return "redirect:" + redirectTo;
        }
        return "redirect:/dashboard?tab=" + returnTab;
    }

    @PostMapping("/notes/{id}/like")
    public String toggleLike(
            @PathVariable Long id,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard?tab=discover") String redirectTo,
            Authentication authentication
    ) {
        try {
            noteInteractionService.toggleLike(id, requireUser(authentication));
        } catch (IllegalArgumentException | SecurityException ignored) {
        }
        return "redirect:" + safeRedirect(redirectTo);
    }

    @PostMapping("/notes/{id}/save")
    public String toggleSave(
            @PathVariable Long id,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard?tab=discover") String redirectTo,
            Authentication authentication
    ) {
        try {
            noteInteractionService.toggleSave(id, requireUser(authentication));
        } catch (IllegalArgumentException | SecurityException ignored) {
        }
        return "redirect:" + safeRedirect(redirectTo);
    }

    @GetMapping("/notes/{id}/attachment")
    public ResponseEntity<Resource> downloadAttachment(@PathVariable Long id, Authentication authentication) {
        try {
            Note note = noteService.getAuthorizedNote(id, requireUser(authentication));
            if (note.getAttachmentStoredName() == null) {
                return ResponseEntity.notFound().build();
            }
            Resource resource = fileStorageService.loadAsResource(note.getAttachmentStoredName());
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            String safeName = new String(
                    (note.getAttachmentName() != null ? note.getAttachmentName() : "belge").getBytes(StandardCharsets.UTF_8),
                    StandardCharsets.ISO_8859_1
            );
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                    .body(resource);
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    private User requireUser(Authentication authentication) {
        return userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
    }

    private String safeRedirect(String path) {
        return (path != null && path.startsWith("/")) ? path : "/dashboard?tab=discover";
    }
}
