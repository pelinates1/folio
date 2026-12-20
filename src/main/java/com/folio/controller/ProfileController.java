package com.folio.controller;

import com.folio.model.Document;
import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.AuthService;
import com.folio.service.DocumentService;
import com.folio.service.FollowService;
import com.folio.service.MessageService;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final DocumentService documentService;
    private final MessageService messageService;
    private final UserDetailsService userDetailsService;
    private final Path avatarStorageDir;

    public ProfileController(
            UserRepository userRepository,
            AuthService authService,
            FollowService followService,
            NoteService noteService,
            DocumentService documentService,
            MessageService messageService,
            UserDetailsService userDetailsService,
            @Value("${folio.upload.dir:./uploads}") String uploadDir
    ) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.followService = followService;
        this.noteService = noteService;
        this.documentService = documentService;
        this.messageService = messageService;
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
            String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
            if (!ALLOWED_IMAGE_EXT.contains(ext) || (!contentType.isEmpty() && !contentType.startsWith("image/"))) {
                throw new IllegalArgumentException("Sadece resim dosyaları (PNG, JPG, JPEG, WEBP) yüklenebilir.");
            }
            byte[] bytes = file.getBytes();
            if (!isValidImageBytes(bytes, ext)) {
                throw new IllegalArgumentException("Geçersiz resim dosyası. Lütfen gerçek bir resim seçin.");
            }

            String canonical = authentication.getName().toLowerCase(Locale.ROOT);
            User user = userRepository.findByUsernameLower(canonical)
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));

            Files.createDirectories(avatarStorageDir);
            if (user.getAvatarFilename() != null && !user.getAvatarFilename().isBlank()) {
                Path currentAvatar = avatarStorageDir.resolve(user.getAvatarFilename()).normalize();
                if (currentAvatar.startsWith(avatarStorageDir) && Files.exists(currentAvatar)
                        && java.util.Arrays.equals(Files.readAllBytes(currentAvatar), bytes)) {
                    throw new IllegalArgumentException("Bu fotoğraf zaten mevcut profil fotoğrafınız.");
                }
            }

            String storedName = UUID.randomUUID() + "." + ext;
            Path target = avatarStorageDir.resolve(storedName).normalize();
            Files.write(target, bytes);

            user.setAvatarFilename(storedName);
            userRepository.save(user);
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
            String cleanFull = fullName == null ? "" : fullName.trim();
            String cleanUser = newUsername == null ? "" : newUsername.trim();
            if (cleanFull.isEmpty()) {
                throw new IllegalArgumentException("Ad Soyad alanı boş bırakılamaz.");
            }
            if (cleanUser.isEmpty()) {
                throw new IllegalArgumentException("Kullanıcı adı boş bırakılamaz.");
            }
            User current = userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
            String existingFull = current.getFullName() == null ? "" : current.getFullName().trim();
            if (existingFull.equals(cleanFull) && current.getUsername().equals(cleanUser)) {
                throw new IllegalArgumentException("Herhangi bir değişiklik yapmadınız.");
            }

            User updated = authService.updateProfileInfo(authentication.getName(), cleanFull, cleanUser);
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
        if (user.isPrivateAccount() == privateAccount) {
            model.addAttribute("privacyError", privateAccount
                    ? "Hesabınız zaten Gizli Hesap olarak seçili."
                    : "Hesabınız zaten Herkese Açık Hesap olarak seçili.");
            populateProfileModel(authentication, model);
            return "profile";
        }
        user.setPrivateAccount(privateAccount);
        userRepository.save(user);
        model.addAttribute("privacySuccess", privateAccount
                ? "Hesabınız gizli olarak ayarlandı."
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
            model.addAttribute("unreadMessageCount", messageService.countUnreadMessages(user));
            model.addAttribute("myNotes", noteService.getMyNotes(user, "all", ""));
            List<Document> myDocs = documentService.getMyDocuments(user, "");
            Map<Long, String> docDates = new HashMap<>();
            Map<Long, String> docExts = new HashMap<>();
            for (Document d : myDocs) {
                docDates.put(d.getId(), d.getCreatedAt() != null ? DATE_FORMATTER.format(d.getCreatedAt()) : "");
                String fn = d.getOriginalFilename();
                if (fn != null && fn.contains(".")) {
                    String ext = fn.substring(fn.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
                    docExts.put(d.getId(), ext.length() > 4 ? ext.substring(0, 4) : ext);
                } else {
                    docExts.put(d.getId(), "BELGE");
                }
            }
            model.addAttribute("myDocuments", myDocs);
            model.addAttribute("docDateByDocId", docDates);
            model.addAttribute("docExtByDocId", docExts);
            if (user.getCreatedAt() != null) {
                model.addAttribute("joinedDate", DATE_FORMATTER.format(user.getCreatedAt()));
            }
            if (user.getAvatarFilename() != null && !user.getAvatarFilename().isBlank()) {
                model.addAttribute("avatarUrl", "/profile/avatar/" + user.getUsername());
            }
        });
    }

    private boolean isValidImageBytes(byte[] bytes, String ext) {
        if (bytes == null || bytes.length < 12) {
            return false;
        }
        if ("webp".equals(ext)) {
            return bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        try {
            return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes)) != null;
        } catch (IOException ex) {
            return false;
        }
    }
}
