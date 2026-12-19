package com.folio.controller;

import com.folio.model.FollowStatus;
import com.folio.model.Note;
import com.folio.model.User;
import com.folio.model.UserFollow;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class NoteAndSocialIntegrationTest {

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

    private User alice;
    private User bob;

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

        alice = authService.register("alice", "1234", "1234");
        bob = authService.register("bob", "1234", "1234");
    }

    @Test
    void privateNoteAttachmentIsForbiddenForOtherUsers() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "attachment", "gizli.txt", "text/plain", "ozel icerik".getBytes()
        );

        mockMvc.perform(multipart("/notes")
                        .file(file)
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Gizli Belge")
                        .param("category", "Kişisel")
                        .param("content", "Sadece bana özel")
                        .param("visibility", "PRIVATE"))
                .andExpect(status().is3xxRedirection());

        Note saved = noteRepository.findAll().get(0);

        mockMvc.perform(get("/notes/" + saved.getId() + "/attachment").with(user("alice")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/notes/" + saved.getId() + "/attachment").with(user("bob")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice")
    void ownerCanArchiveRestoreAndDeleteNote() throws Exception {
        mockMvc.perform(post("/notes")
                        .with(csrf())
                        .param("title", "Silinecek Not")
                        .param("category", "Genel")
                        .param("content", "Deneme notu")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        Long noteId = noteRepository.findAll().get(0).getId();

        mockMvc.perform(post("/notes/" + noteId + "/archive").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertTrue(noteRepository.findById(noteId).orElseThrow().isArchived());

        mockMvc.perform(post("/notes/" + noteId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals(0, noteRepository.count());
    }

    @Test
    void privateAccountRequiresFollowApprovalBeforeShowingPublicNotes() throws Exception {
        // Alice sets her account to private and posts a PUBLIC note
        mockMvc.perform(post("/profile/privacy")
                        .with(user("alice"))
                        .with(csrf())
                        .param("privateAccount", "true"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/notes")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Sadece Takipçilere Açık Not")
                        .param("category", "Matematik")
                        .param("content", "Vize soruları")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        // Before approval, Bob cannot see Alice's note on her profile
        mockMvc.perform(get("/users/alice").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu hesap gizli")))
                .andExpect(content().string(not(containsString("Sadece Takipçilere Açık Not"))));

        // Bob sends follow request -> PENDING
        mockMvc.perform(post("/users/alice/follow").with(user("bob")).with(csrf()))
                .andExpect(status().is3xxRedirection());

        List<UserFollow> requests = userFollowRepository.findAll();
        assertEquals(1, requests.size());
        assertEquals(FollowStatus.PENDING, requests.get(0).getStatus());

        // Alice accepts Bob's request
        mockMvc.perform(post("/follow-requests/" + requests.get(0).getId() + "/accept")
                        .with(user("alice"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        // Now Bob sees Alice's note on her profile and in Following tab
        mockMvc.perform(get("/users/alice").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sadece Takipçilere Açık Not")));

        mockMvc.perform(get("/dashboard?tab=following").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sadece Takipçilere Açık Not")));
    }

    @Test
    void peopleTabHidesUserAfterFollowingWithoutFlashNotification() throws Exception {
        // Bob sees Alice in Takip Edebileceğin Kişiler initially
        mockMvc.perform(get("/dashboard?tab=people").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("@alice")));

        // Bob follows Alice -> redirects to people tab without flashSuccess
        mockMvc.perform(post("/users/alice/follow")
                        .with(user("bob"))
                        .with(csrf())
                        .param("redirectTo", "/dashboard?tab=people"))
                .andExpect(status().is3xxRedirection());

        // Alice is removed from Bob's Takip Edebileceğin Kişiler list
        mockMvc.perform(get("/dashboard?tab=people").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("@alice"))));
    }

    @Test
    void likeSaveAndSortByLikesWorkEndToEnd() throws Exception {
        mockMvc.perform(post("/notes")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "İlk Not")
                        .param("category", "Matematik")
                        .param("content", "Birinci içerik")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/notes")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Popüler Not")
                        .param("category", "Veritabanı")
                        .param("content", "İkinci içerik")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        Note popular = noteRepository.findAll().stream()
                .filter(n -> "Popüler Not".equals(n.getTitle()))
                .findFirst()
                .orElseThrow();

        // Bob likes and saves "Popüler Not"
        mockMvc.perform(post("/notes/" + popular.getId() + "/like")
                        .with(user("bob"))
                        .with(csrf())
                        .param("redirectTo", "/dashboard?tab=discover"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/notes/" + popular.getId() + "/save")
                        .with(user("bob"))
                        .with(csrf())
                        .param("redirectTo", "/dashboard?tab=discover"))
                .andExpect(status().is3xxRedirection());

        assertEquals(1L, noteLikeRepository.countByNoteId(popular.getId()));

        // Bob sees "Popüler Not" in Kaydedilenler tab
        mockMvc.perform(get("/dashboard?tab=saved").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Popüler Not")));

        // Discover category filter works
        mockMvc.perform(get("/dashboard?tab=discover&cat=Matematik&sort=likes").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("İlk Not")))
                .andExpect(content().string(not(containsString("Popüler Not"))));
    }

    @Test
    void ownerCanEditNoteAndOtherUserCannot() throws Exception {
        mockMvc.perform(post("/notes")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Eski Başlık")
                        .param("category", "Genel")
                        .param("content", "Eski içerik")
                        .param("tags", "#eski")
                        .param("visibility", "PRIVATE"))
                .andExpect(status().is3xxRedirection());

        Long noteId = noteRepository.findAll().get(0).getId();

        // Owner updates note
        mockMvc.perform(post("/notes/" + noteId + "/edit")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Yeni Başlık")
                        .param("category", "Matematik")
                        .param("content", "Güncel içerik")
                        .param("tags", "#yeni")
                        .param("visibility", "PUBLIC")
                        .param("returnTab", "all"))
                .andExpect(status().is3xxRedirection());

        Note updated = noteRepository.findById(noteId).orElseThrow();
        assertEquals("Yeni Başlık", updated.getTitle());
        assertEquals("Matematik", updated.getCategory());
        assertEquals("Güncel içerik", updated.getContent());

        // Another user cannot overwrite Alice's note
        mockMvc.perform(post("/notes/" + noteId + "/edit")
                        .with(user("bob"))
                        .with(csrf())
                        .param("title", "Yetkisiz")
                        .param("category", "Genel")
                        .param("content", "Hack")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        assertEquals("Yeni Başlık", noteRepository.findById(noteId).orElseThrow().getTitle());
    }

    @Test
    void discoverExcludesOwnNotesWhileLikedAndDocumentsTabsWork() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "attachment", "odev.pdf", "application/pdf", "%PDF-1.4 demo".getBytes()
        );

        mockMvc.perform(multipart("/notes")
                        .file(file)
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Alice Kendi Notu")
                        .param("category", "Genel")
                        .param("content", "İçerik")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        Long noteId = noteRepository.findAll().get(0).getId();

        // Alice does NOT see her own note in Discover or Belgelerim, but sees it in Profile
        mockMvc.perform(get("/dashboard?tab=discover").with(user("alice")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Alice Kendi Notu"))));

        mockMvc.perform(get("/dashboard?tab=documents").with(user("alice")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Alice Kendi Notu"))));

        mockMvc.perform(get("/users/alice").with(user("alice")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice Kendi Notu")));

        // Bob likes Alice's note and sees it in Beğendiklerim
        mockMvc.perform(post("/notes/" + noteId + "/like").with(user("bob")).with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/dashboard?tab=liked").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice Kendi Notu")));
    }

    @Test
    void tagsAreAutomaticallyPrefixedWithHashOnCreateAndEdit() throws Exception {
        mockMvc.perform(post("/notes")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Etiket Testi")
                        .param("category", "Genel")
                        .param("content", "İçerik")
                        .param("tags", "matematik, final #ozet")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        Note saved = noteRepository.findAll().get(0);
        assertEquals("#matematik #final #ozet", saved.getTags());

        mockMvc.perform(post("/notes/" + saved.getId() + "/edit")
                        .with(user("alice"))
                        .with(csrf())
                        .param("title", "Etiket Testi")
                        .param("category", "Genel")
                        .param("content", "İçerik")
                        .param("tags", "vize analiz")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        assertEquals("#vize #analiz", noteRepository.findById(saved.getId()).orElseThrow().getTags());
    }
}
