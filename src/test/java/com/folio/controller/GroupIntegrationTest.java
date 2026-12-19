package com.folio.controller;

import com.folio.model.StudyGroup;
import com.folio.repository.DocumentRepository;
import com.folio.repository.DocumentShareRepository;
import com.folio.repository.GroupMemberRepository;
import com.folio.repository.MessageRepository;
import com.folio.repository.NoteLikeRepository;
import com.folio.repository.NoteRepository;
import com.folio.repository.NoteSaveRepository;
import com.folio.repository.StudyGroupRepository;
import com.folio.repository.UserFollowRepository;
import com.folio.repository.UserRepository;
import com.folio.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class GroupIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private DocumentShareRepository documentShareRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private NoteLikeRepository noteLikeRepository;

    @Autowired
    private NoteSaveRepository noteSaveRepository;

    @Autowired
    private StudyGroupRepository studyGroupRepository;

    @Autowired
    private GroupMemberRepository groupMemberRepository;

    @Autowired
    private UserFollowRepository userFollowRepository;

    @BeforeEach
    void setUp() {
        messageRepository.deleteAll();
        documentShareRepository.deleteAll();
        documentRepository.deleteAll();
        noteLikeRepository.deleteAll();
        noteSaveRepository.deleteAll();
        noteRepository.deleteAll();
        groupMemberRepository.deleteAll();
        studyGroupRepository.deleteAll();
        userFollowRepository.deleteAll();
        userRepository.deleteAll();

        authService.register("lider", "1234", "1234");
        authService.register("uye", "1234", "1234");
        authService.register("yabanci", "1234", "1234");
    }

    @Test
    void groupNoteIsVisibleToMembersAndHiddenFromOutsiders() throws Exception {
        // Lider creates a study group
        mockMvc.perform(post("/groups")
                        .with(user("lider"))
                        .with(csrf())
                        .param("name", "CI/CD Proje Grubu")
                        .param("description", "Ders proje ekibi"))
                .andExpect(status().is3xxRedirection());

        StudyGroup group = studyGroupRepository.findAll().get(0);
        assertEquals("CI/CD Proje Grubu", group.getName());

        // Lider adds "uye" to the group
        mockMvc.perform(post("/groups/" + group.getId() + "/members")
                        .with(user("lider"))
                        .with(csrf())
                        .param("username", "@uye"))
                .andExpect(status().is3xxRedirection());

        // Lider shares a GROUP note
        mockMvc.perform(post("/notes")
                        .with(user("lider"))
                        .with(csrf())
                        .param("title", "Sadece Grup Notu")
                        .param("category", "Proje")
                        .param("content", "Ekip içi gizli plan")
                        .param("visibility", "GROUP")
                        .param("groupId", String.valueOf(group.getId())))
                .andExpect(status().is3xxRedirection());

        // Member sees it in Group tab
        mockMvc.perform(get("/dashboard?tab=group").with(user("uye")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sadece Grup Notu")));

        // Outsider does NOT see it in Group tab or Discover
        mockMvc.perform(get("/dashboard?tab=group").with(user("yabanci")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Sadece Grup Notu"))));

        mockMvc.perform(get("/dashboard?tab=discover").with(user("yabanci")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Sadece Grup Notu"))));
    }

    @Test
    void canCreateGroupWithMultipleMembersWithoutAtSign() throws Exception {
        mockMvc.perform(post("/groups")
                        .with(user("lider"))
                        .with(csrf())
                        .param("name", "Çoklu Üyeli Ekip")
                        .param("memberUsernames", "uye", "yabanci"))
                .andExpect(status().is3xxRedirection());

        StudyGroup group = studyGroupRepository.findAll().get(0);
        assertEquals(3, groupMemberRepository.findByGroupIdWithUser(group.getId()).size());

        // Creating a duplicate group with the exact same name and same members is rejected
        mockMvc.perform(post("/groups")
                        .with(user("lider"))
                        .with(csrf())
                        .param("name", "Çoklu Üyeli Ekip")
                        .param("memberUsernames", "uye", "yabanci"))
                .andExpect(status().is3xxRedirection());

        assertEquals(1, studyGroupRepository.count());
    }
}
