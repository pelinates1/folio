package com.folio.service;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{3,40}$");
    private static final int MIN_PASSWORD_LENGTH = 4;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(String username, String rawPassword) {
        return register(username, rawPassword, rawPassword);
    }

    /**
     * Validates username, password, confirmation match, and uniqueness before storing a hashed user record.
     */
    @Transactional
    public User register(String username, String rawPassword, String confirmPassword) {
        String normalizedUsername = username == null ? "" : username.trim();
        if (!USERNAME_PATTERN.matcher(normalizedUsername).matches()) {
            throw new IllegalArgumentException(
                    "Kullanıcı adı 3-40 karakter olmalı ve sadece harf, rakam, nokta, tire veya alt çizgi içermelidir."
            );
        }

        if (rawPassword == null || rawPassword.isBlank() || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Şifre en az 4 karakter olmalıdır.");
        }

        if (confirmPassword == null || !rawPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Şifreler birbiriyle eşleşmiyor.");
        }

        String canonicalUsername = normalizedUsername.toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameLower(canonicalUsername)) {
            throw new IllegalArgumentException("Bu kullanıcı adı zaten kullanılıyor.");
        }

        User user = new User(normalizedUsername, canonicalUsername, passwordEncoder.encode(rawPassword));
        return userRepository.save(user);
    }

    /**
     * Verifies the user's current password and updates it to a newly hashed password.
     */
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword, String confirmNewPassword) {
        String canonical = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByUsernameLower(canonical)
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mevcut şifre hatalı.");
        }

        if (newPassword == null || newPassword.isBlank() || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Yeni şifre en az 4 karakter olmalıdır.");
        }

        if (newPassword.equals(currentPassword)) {
            throw new IllegalArgumentException("Yeni şifre mevcut şifre ile aynı olamaz.");
        }

        if (confirmNewPassword == null || !newPassword.equals(confirmNewPassword)) {
            throw new IllegalArgumentException("Yeni şifreler birbiriyle eşleşmiyor.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /**
     * Updates the user's display full name and optionally their unique username.
     */
    @Transactional
    public User updateProfileInfo(String currentUsername, String fullName, String newUsername) {
        String currentCanonical = currentUsername == null ? "" : currentUsername.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByUsernameLower(currentCanonical)
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));

        String cleanFullName = fullName == null ? "" : fullName.trim();
        if (cleanFullName.length() > 80) {
            throw new IllegalArgumentException("Ad soyad en fazla 80 karakter olabilir.");
        }
        user.setFullName(cleanFullName.isEmpty() ? null : cleanFullName);

        String normalizedNewUsername = newUsername == null ? "" : newUsername.trim();
        if (!USERNAME_PATTERN.matcher(normalizedNewUsername).matches()) {
            throw new IllegalArgumentException(
                    "Kullanıcı adı 3-40 karakter olmalı ve sadece harf, rakam, nokta, tire veya alt çizgi içermelidir."
            );
        }

        String newCanonical = normalizedNewUsername.toLowerCase(Locale.ROOT);
        if (!newCanonical.equals(user.getUsernameLower()) && userRepository.existsByUsernameLower(newCanonical)) {
            throw new IllegalArgumentException("Bu kullanıcı adı başka bir kullanıcı tarafından kullanılıyor.");
        }

        user.setUsername(normalizedNewUsername);
        user.setUsernameLower(newCanonical);
        return userRepository.save(user);
    }
}
