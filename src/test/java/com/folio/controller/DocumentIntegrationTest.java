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
import static org.hamcrest.Matchers.not;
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
class DocumentIntegrationTest {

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

        authService.register("belge.sahibi", "1234", "1234");
        authService.register("alici.uye", "1234", "1234");
        authService.register("ucuncu.kisi", "1234", "1234");
    }

    @Test
    void privateDocumentIsIsolatedFromNotesAndCanBeSentToRecipientOrMadePublic() throws Exception {
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "ogrenci_belgesi.pdf", "application/pdf", "%PDF-1.4 ogrenci".getBytes()
        );

        mockMvc.perform(multipart("/documents")
                        .file(pdf)
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("title", "Bahar Dönemi Öğrenci Belgem")
                        .param("category", "Öğrenci Belgesi")
                        .param("description", "2026 bahar dönemi")
                        .param("visibility", "PRIVATE"))
                .andExpect(status().is3xxRedirection());

        Document saved = documentRepository.findAll().get(0);

        // Visible in Belgelerim and Profile's Belgeler tab, NOT in Notlarım
        mockMvc.perform(get("/dashboard?tab=documents").with(user("belge.sahibi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bahar Dönemi Öğrenci Belgem")));

        mockMvc.perform(get("/users/belge.sahibi").with(user("belge.sahibi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("user-tab-notes")))
                .andExpect(content().string(containsString("user-tab-docs")))
                .andExpect(content().string(containsString("Bahar Dönemi Öğrenci Belgem")));

        mockMvc.perform(get("/dashboard?tab=all").with(user("belge.sahibi")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Bahar Dönemi Öğrenci Belgem"))));

        // Private document download forbidden for others
        mockMvc.perform(get("/documents/" + saved.getId() + "/download").with(user("alici.uye")))
                .andExpect(status().isForbidden());

        // Send document to alici.uye
        mockMvc.perform(post("/documents/" + saved.getId() + "/share")
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("recipientUsername", "@alici.uye")
                        .param("message", "Staj başvurusu için"))
                .andExpect(status().is3xxRedirection());

        // Recipient sees sent document in Mesajlar conversation and can download it; third party still forbidden
        mockMvc.perform(get("/dashboard?tab=messages&peer=belge.sahibi").with(user("alici.uye")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bahar Dönemi Öğrenci Belgem")))
                .andExpect(content().string(containsString("Staj başvurusu için")));

        // Sender also sees sent document in Mesajlar conversation (and NOT under Belgelerim card)
        mockMvc.perform(get("/dashboard?tab=messages&peer=alici.uye").with(user("belge.sahibi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bahar Dönemi Öğrenci Belgem")));

        mockMvc.perform(get("/dashboard?tab=documents").with(user("belge.sahibi")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Gönderilenler:"))));

        mockMvc.perform(get("/documents/" + saved.getId() + "/download").with(user("alici.uye")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/documents/" + saved.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isForbidden());

        // Make document PUBLIC (e.g. sharing a certificate) -> visible on profile & downloadable by anyone
        mockMvc.perform(post("/documents/" + saved.getId() + "/visibility")
                        .with(user("belge.sahibi"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/users/belge.sahibi").with(user("ucuncu.kisi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bahar Dönemi Öğrenci Belgem")));

        mockMvc.perform(get("/documents/" + saved.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isOk());

        // Owner deletes document
        mockMvc.perform(post("/documents/" + saved.getId() + "/delete")
                        .with(user("belge.sahibi"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEquals(0, documentRepository.count());
    }

    @Test
    void privateAccountPublicDocumentIsOnlyVisibleAndDownloadableByAcceptedFollowers() throws Exception {
        // belge.sahibi turns account private
        mockMvc.perform(post("/profile/privacy")
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("privateAccount", "true"))
                .andExpect(status().isOk());

        // Uploads one PUBLIC and one PRIVATE document
        MockMultipartFile publicPdf = new MockMultipartFile(
                "file", "sertifika.pdf", "application/pdf", "%PDF-1.4 sertifika".getBytes()
        );
        MockMultipartFile privatePdf = new MockMultipartFile(
                "file", "kimlik.pdf", "application/pdf", "%PDF-1.4 kimlik".getBytes()
        );

        mockMvc.perform(multipart("/documents")
                        .file(publicPdf)
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("title", "Gizli Hesap Herkese Açık Belge")
                        .param("category", "Sertifika")
                        .param("visibility", "PUBLIC"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(multipart("/documents")
                        .file(privatePdf)
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("title", "Gizli Hesap Kişisel Belge")
                        .param("category", "Kişisel")
                        .param("visibility", "PRIVATE"))
                .andExpect(status().is3xxRedirection());

        Document publicDoc = documentRepository.findAll().stream()
                .filter(d -> d.getTitle().equals("Gizli Hesap Herkese Açık Belge"))
                .findFirst().orElseThrow();
        Document privateDoc = documentRepository.findAll().stream()
                .filter(d -> d.getTitle().equals("Gizli Hesap Kişisel Belge"))
                .findFirst().orElseThrow();

        // Non-follower (ucuncu.kisi) cannot see or download PUBLIC doc from a private account
        mockMvc.perform(get("/users/belge.sahibi").with(user("ucuncu.kisi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu hesap gizli")))
                .andExpect(content().string(not(containsString("Gizli Hesap Herkese Açık Belge"))));

        mockMvc.perform(get("/documents/" + publicDoc.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isForbidden());

        // Pending follow request still cannot see or download
        mockMvc.perform(post("/users/belge.sahibi/follow")
                        .with(user("ucuncu.kisi"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/documents/" + publicDoc.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isForbidden());

        // Owner accepts follow request -> follower can now see and download PUBLIC doc, but NOT PRIVATE doc
        Long requestId = userFollowRepository.findAll().get(0).getId();
        mockMvc.perform(post("/follow-requests/" + requestId + "/accept")
                        .with(user("belge.sahibi"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/users/belge.sahibi").with(user("ucuncu.kisi")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Gizli Hesap Herkese Açık Belge")))
                .andExpect(content().string(not(containsString("Gizli Hesap Kişisel Belge"))));

        mockMvc.perform(get("/documents/" + publicDoc.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/documents/" + privateDoc.getId() + "/download").with(user("ucuncu.kisi")))
                .andExpect(status().isForbidden());

        // alici.uye (still not following) remains blocked from private account's PUBLIC doc
        mockMvc.perform(get("/documents/" + publicDoc.getId() + "/download").with(user("alici.uye")))
                .andExpect(status().isForbidden());

        // If owner switches back to public account, non-follower alici.uye can see & download PUBLIC doc, still not PRIVATE doc
        mockMvc.perform(post("/profile/privacy")
                        .with(user("belge.sahibi"))
                        .with(csrf())
                        .param("privateAccount", "false"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/users/belge.sahibi").with(user("alici.uye")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Gizli Hesap Herkese Açık Belge")))
                .andExpect(content().string(not(containsString("Gizli Hesap Kişisel Belge"))));

        mockMvc.perform(get("/documents/" + publicDoc.getId() + "/download").with(user("alici.uye")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/documents/" + privateDoc.getId() + "/download").with(user("alici.uye")))
                .andExpect(status().isForbidden());
    }
}
