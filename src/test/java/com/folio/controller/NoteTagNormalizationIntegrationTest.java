package com.folio.controller;

import com.folio.model.Note;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class NoteTagNormalizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private DocumentShareRepository documentShareRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private NoteLikeRepository noteLikeRepository;

    @Autowired
    private NoteSaveRepository noteSaveRepository;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private GroupMemberRepository groupMemberRepository;

    @Autowired
    private StudyGroupRepository studyGroupRepository;

    @Autowired
    private UserFollowRepository userFollowRepository;

    @Autowired
    private UserRepository userRepository;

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

        authService.register("etiket.ogrenci", "1234", "1234");
    }

    @Test
    void tagsAreAutomaticallyPrefixedWithHashOnCreateAndEdit() throws Exception {
        mockMvc.perform(post("/notes")
                        .with(user("etiket.ogrenci"))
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
                        .with(user("etiket.ogrenci"))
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
