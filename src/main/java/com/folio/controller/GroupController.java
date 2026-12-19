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

import java.util.ArrayList;
import java.util.List;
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
            @RequestParam(value = "memberUsernames", required = false) List<String> memberUsernames,
            @RequestParam(value = "extraUsernames", defaultValue = "") String extraUsernames,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User owner = requireUser(authentication);
            List<String> allToAdd = new ArrayList<>();
            if (memberUsernames != null) {
                allToAdd.addAll(memberUsernames);
            }
            if (!extraUsernames.isBlank()) {
                allToAdd.add(extraUsernames);
            }
            groupService.createGroupWithMembers(owner, name, description, allToAdd);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("flashError", ex.getMessage());
        }
        return "redirect:/dashboard?tab=groups";
    }

    @PostMapping("/groups/{id}/members")
    public String addMember(
            @PathVariable Long id,
            @RequestParam(value = "username", defaultValue = "") String memberUsername,
            @RequestParam(value = "memberUsernames", required = false) List<String> memberUsernames,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User requester = requireUser(authentication);
            List<String> allToAdd = new ArrayList<>();
            if (memberUsernames != null && !memberUsernames.isEmpty()) {
                allToAdd.addAll(memberUsernames);
            } else if (!memberUsername.isBlank()) {
                allToAdd.add(memberUsername);
            }
            if (allToAdd.isEmpty()) {
                throw new IllegalArgumentException("Lütfen eklenecek en az bir üye seçin.");
            }
            groupService.addMembersByUsernames(id, requester, allToAdd);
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
