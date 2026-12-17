package com.folio.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    public static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "txt", "md", "png", "jpg", "jpeg");
    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;

    private final Path notesStorageDir;

    public FileStorageService(@Value("${folio.upload.dir:./uploads}") String uploadDir) {
        this.notesStorageDir = Paths.get(uploadDir, "notes").toAbsolutePath().normalize();
    }

    public record StoredFile(String originalName, String storedName) {
    }

    public String sanitizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("Dosya adı boş olamaz.");
        }
        String baseName = Paths.get(originalFilename).getFileName().toString().trim();
        String cleaned = baseName.replaceAll("[^a-zA-Z0-9._\\-çğıöşüÇĞİÖŞÜ ]", "_");
        if (cleaned.isBlank() || cleaned.startsWith(".")) {
            throw new IllegalArgumentException("Geçersiz dosya adı.");
        }
        return cleaned;
    }

    public String extractAllowedExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new IllegalArgumentException("Dosya uzantısı bulunamadı.");
        }
        String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Desteklenmeyen dosya uzantısı. İzin verilenler: pdf, docx, txt, md, png, jpg.");
        }
        return ext;
    }

    public StoredFile storeNoteAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Yüklenen dosya boş olamaz.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Dosya boyutu en fazla 10 MB olabilir.");
        }
        String cleanName = sanitizeFilename(file.getOriginalFilename());
        String ext = extractAllowedExtension(cleanName);
        String storedName = UUID.randomUUID() + "." + ext;

        try {
            Files.createDirectories(notesStorageDir);
            Path target = notesStorageDir.resolve(storedName).normalize();
            if (!target.startsWith(notesStorageDir)) {
                throw new IllegalArgumentException("Geçersiz dosya yolu.");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return new StoredFile(cleanName, storedName);
        } catch (IOException ex) {
            throw new IllegalStateException("Dosya kaydedilirken hata oluştu.", ex);
        }
    }

    public StoredFile storeTextSample(String originalName, String textContent) {
        String cleanName = sanitizeFilename(originalName);
        String ext = extractAllowedExtension(cleanName);
        String storedName = UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(notesStorageDir);
            Path target = notesStorageDir.resolve(storedName).normalize();
            Files.writeString(target, textContent);
            return new StoredFile(cleanName, storedName);
        } catch (IOException ex) {
            throw new IllegalStateException("Örnek dosya oluşturulamadı.", ex);
        }
    }

    public Resource loadAsResource(String storedName) {
        if (storedName == null || storedName.isBlank()) {
            return null;
        }
        try {
            Path path = notesStorageDir.resolve(storedName).normalize();
            if (!path.startsWith(notesStorageDir) || !Files.exists(path)) {
                return null;
            }
            return new UrlResource(path.toUri());
        } catch (IOException ex) {
            return null;
        }
    }

    public void deleteQuietly(String storedName) {
        if (storedName == null || storedName.isBlank()) {
            return;
        }
        try {
            Path path = notesStorageDir.resolve(storedName).normalize();
            if (path.startsWith(notesStorageDir)) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
        }
    }
}
