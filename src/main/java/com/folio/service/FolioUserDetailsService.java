package com.folio.service;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class FolioUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public FolioUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalized = username == null ? "" : username.trim();
        User user = userRepository.findByUsernameLower(normalized.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("Kullanıcı bulunamadı: " + normalized));

        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles("USER")
                .build();
    }
}
