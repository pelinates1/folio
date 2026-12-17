package com.folio.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        addAuthAttributes(authentication, model);
        return "index";
    }

    @GetMapping("/yardim")
    public String helpPage(Authentication authentication, Model model) {
        addAuthAttributes(authentication, model);
        model.addAttribute("pageTitle", "Yardım ve Kullanım Rehberi");
        model.addAttribute("pageDescription", "FOLİO hesabınızı oluşturduktan sonra not ve belgelerinizi Kişisel, Grup İçi veya Herkese Açık olarak kaydedebilir, arayabilir, arşivleyebilir veya silebilirsiniz.");
        return "info";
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
            model.addAttribute("username", authentication.getName());
        }
    }
}
