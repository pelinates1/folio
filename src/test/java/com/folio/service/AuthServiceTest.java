package com.folio.service;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerCreatesUserWithTrimmedUsernameAndHashedPassword() {
        when(userRepository.existsByUsernameLower("pelin")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = authService.register("  pelin  ", "secret123");

        assertNotNull(created);
        assertEquals("pelin", created.getUsername());
        assertEquals("pelin", created.getUsernameLower());
        assertEquals("$2a$10$hashed", created.getPasswordHash());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerRejectsShortOrInvalidUsername() {
        assertThrows(IllegalArgumentException.class, () -> authService.register("ab", "1234"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("pelin ates", "1234"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("   ", "1234"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsShortOrBlankPassword() {
        assertThrows(IllegalArgumentException.class, () -> authService.register("pelin", "123"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("pelin", "    "));
        assertThrows(IllegalArgumentException.class, () -> authService.register("pelin", null));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsPasswordMismatch() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.register("pelin", "secret123", "farkli123")
        );

        assertEquals("Şifreler birbiriyle eşleşmiyor.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateUsernameIgnoreCase() {
        when(userRepository.existsByUsernameLower("pelin")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.register("Pelin", "1234")
        );

        assertEquals("Bu kullanıcı adı zaten kullanılıyor.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordUpdatesHashWhenCurrentMatches() {
        User existing = new User("pelin", "pelin", "$2a$10$old");
        when(userRepository.findByUsernameLower("pelin")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("oldPass", "$2a$10$old")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("$2a$10$new");

        authService.changePassword("pelin", "oldPass", "newPass123", "newPass123");

        assertEquals("$2a$10$new", existing.getPasswordHash());
        verify(userRepository).save(existing);
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User existing = new User("pelin", "pelin", "$2a$10$old");
        when(userRepository.findByUsernameLower("pelin")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("wrong", "$2a$10$old")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword("pelin", "wrong", "newPass123", "newPass123")
        );

        assertEquals("Mevcut şifre hatalı.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordRejectsSameAsCurrentPassword() {
        User existing = new User("pelin", "pelin", "$2a$10$old");
        when(userRepository.findByUsernameLower("pelin")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("samePass", "$2a$10$old")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.changePassword("pelin", "samePass", "samePass", "samePass")
        );

        assertEquals("Yeni şifre mevcut şifre ile aynı olamaz.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateProfileInfoUpdatesFullNameAndUniqueUsername() {
        User existing = new User("pelin.ates", "pelin.ates", "$2a$10$hash");
        when(userRepository.findByUsernameLower("pelin.ates")).thenReturn(Optional.of(existing));
        when(userRepository.existsByUsernameLower("pelin.yeni")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User updated = authService.updateProfileInfo("pelin.ates", "Pelin Ateş", "pelin.yeni");

        assertEquals("Pelin Ateş", updated.getFullName());
        assertEquals("Pelin Ateş", updated.getDisplayName());
        assertEquals("pelin.yeni", updated.getUsername());
        assertEquals("pelin.yeni", updated.getUsernameLower());
    }

    @Test
    void updateProfileInfoRejectsDuplicateUsername() {
        User existing = new User("pelin.ates", "pelin.ates", "$2a$10$hash");
        when(userRepository.findByUsernameLower("pelin.ates")).thenReturn(Optional.of(existing));
        when(userRepository.existsByUsernameLower("zeynep.kaya")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> authService.updateProfileInfo("pelin.ates", "Pelin Ateş", "zeynep.kaya")
        );

        assertEquals("Bu kullanıcı adı başka bir kullanıcı tarafından kullanılıyor.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }
}
