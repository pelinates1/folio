package com.folio.controller;

import com.folio.model.Document;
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
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
class MessageIntegrationTest {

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

        authService.register("selin.chat", "1234", "1234");
        authService.register("kerem.chat", "1234", "1234");
    }

    @Test
    void usersCanExchangeDirectMessagesAndAttachDocumentsInChat() throws Exception {
        // Upload a private certificate as selin.chat
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "java_sertifika.pdf", "application/pdf", "%PDF-1.4 cert".getBytes()
        );
        mockMvc.perform(multipart("/documents")
                        .file(pdf)
                        .with(user("selin.chat"))
                        .with(csrf())
                        .param("title", "Java Başarı Sertifikam")
                        .param("category", "Sertifika")
                        .param("visibility", "PRIVATE"))
                .andExpect(status().is3xxRedirection());

        Document cert = documentRepository.findAll().get(0);

        // Send a chat message with the attached document from selin.chat to kerem.chat
        mockMvc.perform(post("/messages")
                        .with(user("selin.chat"))
                        .with(csrf())
                        .param("recipientUsername", "kerem.chat")
                        .param("content", "Sertifikamı inceleyebilir misin?")
                        .param("documentId", String.valueOf(cert.getId())))
                .andExpect(status().is3xxRedirection());

        // kerem.chat sees conversation, message text, and document; can download it
        mockMvc.perform(get("/dashboard?tab=messages").with(user("kerem.chat")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sertifikamı inceleyebilir misin?")))
                .andExpect(content().string(containsString("Java Başarı Sertifikam")));

        mockMvc.perform(get("/documents/" + cert.getId() + "/download").with(user("kerem.chat")))
                .andExpect(status().isOk());

        // kerem.chat replies with plain text
        mockMvc.perform(post("/messages")
                        .with(user("kerem.chat"))
                        .with(csrf())
                        .param("recipientUsername", "selin.chat")
                        .param("content", "Harika görünüyor, tebrikler!"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/dashboard?tab=messages&peer=kerem.chat").with(user("selin.chat")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Harika görünüyor, tebrikler!")));

        assertEquals(2, messageRepository.count());

        // Direct computer file upload in chat (without uploading to Belgelerim)
        MockMultipartFile directFile = new MockMultipartFile(
                "file", "sunum_notu.pdf", "application/pdf", "%PDF-1.4 sunum".getBytes()
        );
        mockMvc.perform(multipart("/messages")
                        .file(directFile)
                        .with(user("kerem.chat"))
                        .with(csrf())
                        .param("recipientUsername", "selin.chat")
                        .param("content", "Bilgisayardan direkt gönderdim"))
                .andExpect(status().is3xxRedirection());

        assertEquals(1, documentRepository.count());
        var directMsg = messageRepository.findAllForUser(
                userRepository.findByUsernameLower("selin.chat").orElseThrow().getId()
        ).get(0);

        mockMvc.perform(get("/dashboard?tab=messages&peer=kerem.chat").with(user("selin.chat")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("sunum_notu.pdf")));

        mockMvc.perform(get("/messages/" + directMsg.getId() + "/attachment").with(user("selin.chat")))
                .andExpect(status().isOk());
    }

    @Test
    void unreadMessageCountIncrementsAndClearsWhenConversationOpened() throws Exception {
        mockMvc.perform(post("/messages")
                        .with(user("selin.chat"))
                        .with(csrf())
                        .param("recipientUsername", "kerem.chat")
                        .param("content", "Yeni okunmamis mesaj"))
                .andExpect(status().is3xxRedirection());

        Long keremId = userRepository.findByUsernameLower("kerem.chat").orElseThrow().getId();
        assertEquals(1L, messageRepository.countByRecipientIdAndReadByRecipientFalse(keremId));

        // Opening Messages with selin.chat marks it as read
        mockMvc.perform(get("/dashboard?tab=messages&peer=selin.chat").with(user("kerem.chat")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yeni okunmamis mesaj")));

        assertEquals(0L, messageRepository.countByRecipientIdAndReadByRecipientFalse(keremId));
    }
}
