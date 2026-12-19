package com.folio.controller;

import com.folio.model.Document;
import com.folio.model.NoteVisibility;
import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.DocumentService;
import com.folio.service.FileStorageService;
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
public class DocumentController {

    private final DocumentService documentService;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public DocumentController(
            DocumentService documentService,
            UserRepository userRepository,
            FileStorageService fileStorageService
    ) {
        this.documentService = documentService;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/documents")
    public String uploadDocument(
            @RequestParam("title") String title,
            @RequestParam("category") String category,
            @RequestParam(value = "description", defaultValue = "") String description,
            @RequestParam(value = "visibility", defaultValue = "PRIVATE") String visibility,
            @RequestParam("file") MultipartFile file,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User currentUser = requireUser(authentication);
            NoteVisibility vis = NoteVisibility.valueOf(visibility.toUpperCase(Locale.ROOT));
            documentService.uploadDocument(currentUser, title, category, description, vis, file);
            redirectAttributes.addFlashAttribute("actionFeedback", "uploaded");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=documents";
    }

    @PostMapping("/documents/{id}/share")
    public String shareDocument(
            @PathVariable Long id,
            @RequestParam("recipientUsername") String recipientUsername,
            @RequestParam(value = "message", defaultValue = "") String message,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            documentService.shareWithUser(id, requireUser(authentication), recipientUsername, message);
            redirectAttributes.addFlashAttribute("actionFeedback", "sent");
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=documents";
    }

    @PostMapping("/documents/{id}/visibility")
    public String toggleVisibility(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            documentService.toggleVisibility(id, requireUser(authentication));
            redirectAttributes.addFlashAttribute("actionFeedback", "updated");
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=documents";
    }

    @PostMapping("/documents/{id}/delete")
    public String deleteDocument(
            @PathVariable Long id,
            @RequestParam(value = "redirectTo", defaultValue = "/dashboard?tab=documents") String redirectTo,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            documentService.deleteDocument(id, requireUser(authentication));
            redirectAttributes.addFlashAttribute("actionFeedback", "deleted");
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        String target = (redirectTo != null && redirectTo.startsWith("/")) ? redirectTo : "/dashboard?tab=documents";
        return "redirect:" + target;
    }

    @GetMapping("/documents/{id}/download")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id, Authentication authentication) {
        try {
            Document doc = documentService.getAuthorizedDocument(id, requireUser(authentication));
            Resource resource = fileStorageService.loadAsResource(doc.getStoredFilename());
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            String safeName = new String(
                    doc.getOriginalFilename().getBytes(StandardCharsets.UTF_8),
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
}
