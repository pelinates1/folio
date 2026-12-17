package com.folio.controller;

import com.folio.model.User;
import com.folio.repository.UserRepository;
import com.folio.service.GroupService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;

@Controller
public class GroupController {

    private final GroupService groupService;
    private final UserRepository userRepository;

    public GroupController(GroupService groupService, UserRepository userRepository) {
        this.groupService = groupService;
        this.userRepository = userRepository;
    }

    @PostMapping("/groups")
    public String createGroup(
            @RequestParam("name") String name,
            @RequestParam(value = "description", defaultValue = "") String description,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User owner = requireUser(authentication);
            groupService.createGroup(owner, name, description);
            redirectAttributes.addFlashAttribute("flashSuccess", "Çalışma grubu oluşturuldu.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=groups";
    }

    @PostMapping("/groups/{id}/members")
    public String addMember(
            @PathVariable Long id,
            @RequestParam("username") String memberUsername,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User requester = requireUser(authentication);
            groupService.addMemberByUsername(id, requester, memberUsername);
            redirectAttributes.addFlashAttribute("flashSuccess", "Üye gruba eklendi.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=groups";
    }

    private User requireUser(Authentication authentication) {
        return userRepository.findByUsernameLower(authentication.getName().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
    }
}
