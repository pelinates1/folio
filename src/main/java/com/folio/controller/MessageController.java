package com.folio.controller;

import com.folio.model.Message;
import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.FileStorageService;
import com.folio.service.MessageService;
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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Controller
public class MessageController {

    private final MessageService messageService;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public MessageController(
            MessageService messageService,
            UserRepository userRepository,
            FileStorageService fileStorageService
    ) {
        this.messageService = messageService;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/messages")
    public String sendMessage(
            @RequestParam("recipientUsername") String recipientUsername,
            @RequestParam(value = "content", defaultValue = "") String content,
            @RequestParam(value = "documentId", required = false) Long documentId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String cleanPeer = recipientUsername == null ? "" : recipientUsername.trim();
        if (cleanPeer.startsWith("@")) {
            cleanPeer = cleanPeer.substring(1);
        }
        try {
            User sender = userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            messageService.sendMessage(sender, cleanPeer, content, documentId, file);
        } catch (IllegalArgumentException | SecurityException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        if (cleanPeer.isEmpty()) {
            return "redirect:/dashboard?tab=messages";
        }
        return "redirect:/dashboard?tab=messages&peer=" + URLEncoder.encode(cleanPeer, StandardCharsets.UTF_8);
    }

    @GetMapping("/messages/{id}/attachment")
    public ResponseEntity<Resource> downloadMessageAttachment(@PathVariable Long id, Authentication authentication) {
        try {
            User viewer = userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            Message msg = messageService.getAuthorizedMessage(id, viewer);
            if (msg.getAttachmentStoredName() == null) {
                return ResponseEntity.notFound().build();
            }
            Resource resource = fileStorageService.loadAsResource(msg.getAttachmentStoredName());
            if (resource == null) {
                return ResponseEntity.notFound().build();
            }
            String origName = msg.getAttachmentName() != null ? msg.getAttachmentName() : "dosya";
            String safeName = new String(origName.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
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
}
