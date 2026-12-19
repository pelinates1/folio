package com.folio.controller;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import java.util.Locale;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final UserRepository userRepository;

    public HomeController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        addAuthAttributes(authentication, model);
        return "index";
    }

    @GetMapping("/yardim")
    public String helpPage(Authentication authentication, Model model) {
        addAuthAttributes(authentication, model);
        model.addAttribute("pageTitle", "Yardım Merkezi");
        return "help";
    }

    @GetMapping("/kosullar")
    public String legalPage(Authentication authentication, Model model) {
        addAuthAttributes(authentication, model);
        model.addAttribute("pageTitle", "Koşullar ve Gizlilik İlkesi");
        model.addAttribute("pageDescription", "FOLİO üzerinde paylaştığınız içeriklerin görünürlük düzeyini siz belirlersiniz. Kişisel notlarınız yalnızca sizin erişiminize açıktır.");
        return "info";
    }

    private void addAuthAttributes(Authentication authentication, Model model) {
        boolean authenticated = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);

        model.addAttribute("authenticated", authenticated);
        if (authenticated) {
            String username = authentication.getName();
            model.addAttribute("username", username);
            userRepository.findByUsernameLower(username.toLowerCase(Locale.ROOT)).ifPresent(user -> populateDrawerUser(user, model));
        }
    }

    private void populateDrawerUser(User user, Model model) {
        model.addAttribute("displayName", user.getDisplayName());
        model.addAttribute("userInitial", user.getDisplayInitial());
        model.addAttribute("isPrivateAccount", user.isPrivateAccount());
        if (user.getAvatarFilename() != null && !user.getAvatarFilename().isBlank()) {
            model.addAttribute("avatarUrl", "/profile/avatar/" + user.getUsername());
        }
    }
}
