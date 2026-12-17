package com.folio;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class FolioApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void homePageRendersWebShowcaseWithLoginAndRegister() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FOLİO")))
                .andExpect(content().string(containsString("Giriş Yap")))
                .andExpect(content().string(containsString("Kayıt Ol")))
                .andExpect(content().string(containsString("Yardıma mı ihtiyacınız var?")))
                .andExpect(content().string(containsString("Koşullar ve Gizlilik İlkesi")));
    }

    @Test
    void infoPagesRenderSuccessfully() throws Exception {
        mockMvc.perform(get("/yardim")).andExpect(status().isOk());
        mockMvc.perform(get("/kosullar")).andExpect(status().isOk());
    }

    @Test
    void loginPageShowsSimpleUsernamePasswordForm() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kullanıcı Adı")))
                .andExpect(content().string(containsString("Şifre")))
                .andExpect(content().string(containsString("Giriş Yap")))
                .andExpect(content().string(containsString("ya da")))
                .andExpect(content().string(containsString("Kayıt Ol")));
    }

    @Test
    void healthEndpointReturnsUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.app").value("FOLIO"));
    }
}
