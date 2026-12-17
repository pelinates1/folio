package com.folio.controller;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.AuthService;
import com.folio.service.FollowService;
import com.folio.service.NoteService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Controller
public class ProfileController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of("png", "jpg", "jpeg", "webp");

    private final UserRepository userRepository;
    private final AuthService authService;
    private final FollowService followService;
    private final NoteService noteService;
    private final UserDetailsService userDetailsService;
    private final Path avatarStorageDir;

    public ProfileController(
            UserRepository userRepository,
            AuthService authService,
            FollowService followService,
            NoteService noteService,
            UserDetailsService userDetailsService,
            @Value("${folio.upload.dir:./uploads}") String uploadDir
    ) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.followService = followService;
        this.noteService = noteService;
        this.userDetailsService = userDetailsService;
        this.avatarStorageDir = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
    }

    @GetMapping("/profile")
    public String profilePage(Authentication authentication, Model model) {
        populateProfileModel(authentication, model);
        return "profile";
    }

    @PostMapping("/profile/avatar")
    public String uploadAvatar(
            @RequestParam("avatar") MultipartFile file,
            Authentication authentication,
            Model model
    ) {
        try {
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Lütfen bir profil fotoğrafı seçin.");
            }
            String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
            int dot = original.lastIndexOf('.');
            String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
            if (!ALLOWED_IMAGE_EXT.contains(ext)) {
                throw new IllegalArgumentException("Sadece PNG, JPG, JPEG veya WEBP formatında fotoğraf yüklenebilir.");
            }

            Files.createDirectories(avatarStorageDir);
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = avatarStorageDir.resolve(storedName).normalize();
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

            String canonical = authentication.getName().toLowerCase(Locale.ROOT);
            User user = userRepository.findByUsernameLower(canonical)
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            user.setAvatarFilename(storedName);
            userRepository.save(user);

            model.addAttribute("avatarSuccess", "Profil fotoğrafınız güncellendi.");
        } catch (IllegalArgumentException ex) {
            model.addAttribute("avatarError", ex.getMessage());
        } catch (IOException ex) {
            model.addAttribute("avatarError", "Fotoğraf kaydedilirken bir hata oluştu.");
        }
        populateProfileModel(authentication, model);
        return "profile";
    }

    @GetMapping("/profile/avatar/{username}")
    public ResponseEntity<Resource> serveAvatar(@PathVariable String username) {
        String canonical = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByUsernameLower(canonical).orElse(null);
        if (user == null || user.getAvatarFilename() == null || user.getAvatarFilename().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        try {
            Path filePath = avatarStorageDir.resolve(user.getAvatarFilename()).normalize();
            if (!filePath.startsWith(avatarStorageDir) || !Files.exists(filePath)) {
                return ResponseEntity.notFound().build();
            }
            Resource resource = new UrlResource(filePath.toUri());
            String contentType = Files.probeContentType(filePath);
            MediaType mediaType = contentType != null ? MediaType.parseMediaType(contentType) : MediaType.IMAGE_PNG;
            return ResponseEntity.ok().contentType(mediaType).body(resource);
        } catch (IOException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/profile/info")
    public String updateProfileInfo(
            @RequestParam(value = "fullName", defaultValue = "") String fullName,
            @RequestParam(value = "username", defaultValue = "") String newUsername,
            Authentication authentication,
            Model model
    ) {
        Authentication effectiveAuth = authentication;
        try {
            User updated = authService.updateProfileInfo(authentication.getName(), fullName, newUsername);
            if (!updated.getUsername().equals(authentication.getName())) {
                UserDetails updatedDetails = userDetailsService.loadUserByUsername(updated.getUsername());
                UsernamePasswordAuthenticationToken newAuth = new UsernamePasswordAuthenticationToken(
                        updatedDetails,
                        authentication.getCredentials(),
                        updatedDetails.getAuthorities()
                );
                newAuth.setDetails(authentication.getDetails());
                SecurityContextHolder.getContext().setAuthentication(newAuth);
                effectiveAuth = newAuth;
            }
            model.addAttribute("infoSuccess", "Profil bilgileriniz güncellendi.");
        } catch (IllegalArgumentException ex) {
            model.addAttribute("infoError", ex.getMessage());
        }
        populateProfileModel(effectiveAuth, model);
        return "profile";
    }

    @PostMapping("/profile/privacy")
    public String updatePrivacy(
            @RequestParam(value = "privateAccount", defaultValue = "false") boolean privateAccount,
            Authentication authentication,
            Model model
    ) {
        String canonical = authentication.getName().toLowerCase(Locale.ROOT);
        User user = userRepository.findByUsernameLower(canonical)
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
        user.setPrivateAccount(privateAccount);
        userRepository.save(user);
        model.addAttribute("privacySuccess", privateAccount
                ? "Hesabınız gizli olarak ayarlandı. Artık takip isteklerini siz onaylayacaksınız."
                : "Hesabınız herkese açık olarak ayarlandı.");
        populateProfileModel(authentication, model);
        return "profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(
            @RequestParam(value = "currentPassword", defaultValue = "") String currentPassword,
            @RequestParam(value = "newPassword", defaultValue = "") String newPassword,
            @RequestParam(value = "confirmNewPassword", defaultValue = "") String confirmNewPassword,
            Authentication authentication,
            Model model
    ) {
        try {
            authService.changePassword(authentication.getName(), currentPassword, newPassword, confirmNewPassword);
            model.addAttribute("successMessage", "Şifreniz başarıyla güncellendi.");
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        populateProfileModel(authentication, model);
        return "profile";
    }

    private void populateProfileModel(Authentication authentication, Model model) {
        String username = authentication.getName();
        model.addAttribute("username", username);
        model.addAttribute("displayName", username);
        model.addAttribute("fullName", "");
        model.addAttribute("userInitial", username.substring(0, 1).toUpperCase(Locale.ROOT));

        userRepository.findByUsernameLower(username.toLowerCase(Locale.ROOT)).ifPresent(user -> {
            model.addAttribute("username", user.getUsername());
            model.addAttribute("displayName", user.getDisplayName());
            model.addAttribute("fullName", user.getFullName() != null ? user.getFullName() : "");
            model.addAttribute("userInitial", user.getDisplayInitial());
            model.addAttribute("isPrivateAccount", user.isPrivateAccount());
            model.addAttribute("pendingCount", followService.getPendingRequestsFor(user).size());
            model.addAttribute("myNotes", noteService.getMyNotes(user, "all", ""));
            if (user.getCreatedAt() != null) {
                model.addAttribute("joinedDate", DATE_FORMATTER.format(user.getCreatedAt()));
            }
            if (user.getAvatarFilename() != null && !user.getAvatarFilename().isBlank()) {
                model.addAttribute("avatarUrl", "/profile/avatar/" + user.getUsername());
            }
        });
    }
}
