package com.folio.service;

import com.folio.model.User;
import com.folio.repository.UserRepository;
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
}
