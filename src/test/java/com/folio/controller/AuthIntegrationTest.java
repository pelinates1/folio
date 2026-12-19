package com.folio.controller;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private DocumentShareRepository documentShareRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private UserRepository userRepository;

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
    }

    @Test
    void unauthenticatedUserIsRedirectedFromDashboardToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void userCanRegisterLoginAccessDashboardAndLogout() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "parola123")
                        .param("confirmPassword", "parola123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered=true"));

        assertEquals(1, userRepository.count());

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "parola123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pelin")))
                .andExpect(content().string(containsString("Profilim")))
                .andExpect(content().string(containsString("Ayarlar")))
                .andExpect(content().string(containsString("Çıkış Yap")));

        mockMvc.perform(get("/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Şifre Değiştir")));

        mockMvc.perform(post("/profile/password")
                        .with(csrf())
                        .session(session)
                        .param("currentPassword", "parola123")
                        .param("newPassword", "yeniParola123")
                        .param("confirmNewPassword", "yeniParola123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Şifreniz başarıyla güncellendi.")));

        mockMvc.perform(post("/logout").with(csrf()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void registrationRejectsMismatchedConfirmPassword() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "parola123")
                        .param("confirmPassword", "yanlis123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Şifreler birbiriyle eşleşmiyor.")));

        assertEquals(0, userRepository.count());
    }

    @Test
    void duplicateRegistrationShowsErrorMessage() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "parola123")
                        .param("confirmPassword", "parola123"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "PELIN")
                        .param("password", "baska123")
                        .param("confirmPassword", "baska123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu kullanıcı adı zaten kullanılıyor.")));

        assertEquals(1, userRepository.count());
    }

    @Test
    void wrongPasswordRedirectsToLoginError() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "parola123")
                        .param("confirmPassword", "parola123"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "pelin")
                        .param("password", "yanlis"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        mockMvc.perform(get("/login?error=true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kullanıcı adı veya şifre hatalı.")));
    }
}
