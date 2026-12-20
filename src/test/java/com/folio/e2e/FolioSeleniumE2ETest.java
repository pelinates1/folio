package com.folio.e2e;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FolioSeleniumE2ETest {

    @LocalServerPort
    private int port;

    @Autowired
    private AuthService authService;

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

    private WebDriver driver;
    private WebDriverWait wait;

    private String baseUrl() {
        return "http://localhost:" + port;
    }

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

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--remote-allow-origins=*");
        options.addArguments("--window-size=1440,1100");

        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));
        wait.ignoring(org.openqa.selenium.WebDriverException.class);
    }

    @AfterEach
    void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    private void safeClick(By locator) {
        WebElement el = wait.until(ExpectedConditions.presenceOfElementLocated(locator));
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", el
        );
        try {
            wait.until(ExpectedConditions.elementToBeClickable(el)).click();
        } catch (Exception ex) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
        }
    }

    private void waitUntilRemoved(By locator) {
        wait.until(d -> {
            try {
                return d.findElements(locator).isEmpty();
            } catch (Exception ignored) {
                return false;
            }
        });
    }

    private void loginAs(String username, String password) {
        driver.get(baseUrl() + "/login");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("username"))).sendKeys(username);
        driver.findElement(By.id("password")).sendKeys(password);
        safeClick(By.cssSelector("button[type='submit']"));
        wait.until(ExpectedConditions.urlContains("/dashboard"));
    }

    private void waitForFeedbackOverlayToDisappear() {
        wait.until(d -> {
            try {
                WebElement overlay = d.findElement(By.id("upload-status-overlay"));
                String feedback = overlay.getAttribute("data-action-feedback");
                return (feedback == null || feedback.isBlank()) && !overlay.isDisplayed();
            } catch (org.openqa.selenium.StaleElementReferenceException | org.openqa.selenium.NoSuchElementException ex) {
                return false;
            }
        });
    }

    @Test
    void userCanRegisterAndLoginFromHomepage() {
        driver.get(baseUrl() + "/");
        assertTrue(driver.getTitle().contains("FOLİO"));

        // Navigate to registration page
        driver.get(baseUrl() + "/register");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("username"))).sendKeys("e2e.ogrenci");
        driver.findElement(By.id("password")).sendKeys("parola123");
        driver.findElement(By.id("confirmPassword")).sendKeys("parola123");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        // Redirects to login?registered=true
        wait.until(ExpectedConditions.urlContains("/login?registered=true"));

        // Sign in with new account
        driver.findElement(By.id("username")).sendKeys("e2e.ogrenci");
        driver.findElement(By.id("password")).sendKeys("parola123");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        wait.until(ExpectedConditions.urlContains("/dashboard"));
        assertTrue(driver.getPageSource().contains("Ana Sayfa"));
        assertTrue(driver.getPageSource().contains("Takip Edilenler"));
        assertTrue(driver.getPageSource().contains("Takip Edebileceğin Kişiler"));
    }

    @Test
    void userCanCreateEditValidateNoChangeArchiveAndDeleteNote() throws Exception {
        authService.register("not.sahibi", "parola123", "parola123");
        loginAs("not.sahibi", "parola123");

        // Go to Notlarım
        driver.get(baseUrl() + "/dashboard?tab=all");

        // Open "+" compose modal
        wait.until(ExpectedConditions.elementToBeClickable(By.id("open-compose-btn"))).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("noteTitle")));

        Path sampleFile = Files.createTempFile("folio-e2e-", ".txt");
        Files.writeString(sampleFile, "Selenium E2E ornek belge icerigi", StandardCharsets.UTF_8);

        try {
            driver.findElement(By.id("noteTitle")).sendKeys("E2E Test Notu");
            driver.findElement(By.id("noteCategory")).sendKeys("Yazılım Testi");
            new Select(driver.findElement(By.id("noteVisibility"))).selectByValue("PUBLIC");
            driver.findElement(By.id("noteContent")).sendKeys("Selenium ile uçtan uca oluşturulan not.");
            driver.findElement(By.id("noteTags")).sendKeys("#selenium #e2e");
            driver.findElement(By.id("noteAttachment")).sendKeys(sampleFile.toAbsolutePath().toString());
            safeClick(By.cssSelector("#compose-modal button[type='submit']"));

            wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "E2E Test Notu"));
            waitForFeedbackOverlayToDisappear();

            // Open Edit modal and submit without changes -> should show warning
            safeClick(By.cssSelector(".js-edit-note-btn"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("editNoteTitle")));
            safeClick(By.cssSelector("#edit-modal button[type='submit']"));

            WebElement noChangeAlert = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("edit-no-change-alert")));
            assertTrue(noChangeAlert.getText().contains("Herhangi bir değişiklik yapmadınız"));

            // Now actually edit the title and submit
            WebElement editTitleInput = driver.findElement(By.id("editNoteTitle"));
            editTitleInput.clear();
            editTitleInput.sendKeys("E2E Güncellenmiş Not");
            safeClick(By.cssSelector("#edit-modal button[type='submit']"));

            wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "E2E Güncellenmiş Not"));
            waitForFeedbackOverlayToDisappear();

            // Delete via custom red-accent confirmation dialog
            safeClick(By.cssSelector(".js-delete-note-btn"));
            WebElement confirmTitle = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("delete-modal-title")));
            assertTrue(confirmTitle.getText().contains("E2E Güncellenmiş Not silinsin mi?"));

            safeClick(By.cssSelector("#delete-note-form button[type='submit']"));
            wait.until(ExpectedConditions.urlContains("/dashboard?tab=all"));
            waitForFeedbackOverlayToDisappear();

            assertFalse(driver.getPageSource().contains("E2E Güncellenmiş Not"));
        } finally {
            Files.deleteIfExists(sampleFile);
        }
    }

    @Test
    void socialDiscoverLikeSaveFollowAndProfileDisplayNameFlow() throws Exception {
        authService.register("yazar.e2e", "parola123", "parola123");
        authService.register("okuyucu.e2e", "parola123", "parola123");

        // Author updates Display Name on /profile and creates a PUBLIC note
        loginAs("yazar.e2e", "parola123");
        driver.get(baseUrl() + "/profile");
        WebElement fullNameInput = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("fullName")));
        fullNameInput.clear();
        fullNameInput.sendKeys("Zeynep Yazar");
        driver.findElement(By.cssSelector("form[action='/profile/info'] button[type='submit']")).click();
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Zeynep Yazar"));

        driver.get(baseUrl() + "/dashboard?tab=all");
        wait.until(ExpectedConditions.elementToBeClickable(By.id("open-compose-btn"))).click();
        Path sampleFile = Files.createTempFile("folio-pub-", ".txt");
        Files.writeString(sampleFile, "Herkese acik ders notu", StandardCharsets.UTF_8);
        try {
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("noteTitle"))).sendKeys("Algoritma Notları");
            driver.findElement(By.id("noteCategory")).sendKeys("Algoritmalar");
            new Select(driver.findElement(By.id("noteVisibility"))).selectByValue("PUBLIC");
            driver.findElement(By.id("noteContent")).sendKeys("BFS ve DFS karşılaştırması.");
            driver.findElement(By.id("noteTags")).sendKeys("#algoritma");
            driver.findElement(By.id("noteAttachment")).sendKeys(sampleFile.toAbsolutePath().toString());
            safeClick(By.cssSelector("#compose-modal button[type='submit']"));
            wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Algoritma Notları"));

            // Reader signs in and discovers the author's note
            driver.manage().deleteAllCookies();
            loginAs("okuyucu.e2e", "parola123");

            assertTrue(driver.getPageSource().contains("Algoritma Notları"));
            assertTrue(driver.getPageSource().contains("Zeynep Yazar"));

            // Reader likes and saves the note
            safeClick(By.cssSelector("form[action$='/like'] button"));
            wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(".social-action-btn.is-liked")));

            safeClick(By.cssSelector("form[action$='/save'] button"));
            wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(".social-action-btn.is-saved")));

            // Verify note appears in Beğendiklerim and Kaydedilenler
            driver.get(baseUrl() + "/dashboard?tab=liked");
            assertTrue(driver.getPageSource().contains("Algoritma Notları"));

            driver.get(baseUrl() + "/dashboard?tab=saved");
            assertTrue(driver.getPageSource().contains("Algoritma Notları"));

            // Reader follows author from Takip Edebileceğin Kişiler -> author disappears from list
            driver.get(baseUrl() + "/dashboard?tab=people");
            assertTrue(driver.getPageSource().contains("@yazar.e2e"));
            By followAuthorBtn = By.cssSelector("form[action*='/users/yazar.e2e/follow'] button");
            safeClick(followAuthorBtn);
            waitUntilRemoved(followAuthorBtn);
            assertFalse(driver.getPageSource().contains("@yazar.e2e"));
        } finally {
            Files.deleteIfExists(sampleFile);
        }
    }

    @Test
    void studyGroupAndPrivateAccountFollowRequestFlow() {
        authService.register("gizli.sahip", "parola123", "parola123");
        authService.register("istek.gonderen", "parola123", "parola123");

        // Owner sets account to Private and creates a Study Group with member
        loginAs("gizli.sahip", "parola123");
        driver.get(baseUrl() + "/profile");
        WebElement privateRadio = wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("input[name='privateAccount'][value='true']")));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'}); arguments[0].click();", privateRadio);
        WebElement savePrivacyBtn = driver.findElement(By.cssSelector("form[action='/profile/privacy'] button[type='submit']"));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'}); arguments[0].click();", savePrivacyBtn);
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Hesabınız gizli olarak ayarlandı"));

        driver.get(baseUrl() + "/dashboard?tab=groups");
        wait.until(ExpectedConditions.elementToBeClickable(By.id("open-group-modal-btn"))).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("#group-create-modal input[name='name']")))
                .sendKeys("E2E Proje Ekibi");
        driver.findElement(By.cssSelector("#group-create-modal button[type='submit']")).click();
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "E2E Proje Ekibi"));

        safeClick(By.cssSelector(".js-toggle-add-member"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".add-member-form input[name='username']")))
                .sendKeys("istek.gonderen");
        driver.findElement(By.cssSelector(".add-member-form button[type='submit']")).click();
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "@istek.gonderen"));

        // Second user sends follow request to private account
        driver.manage().deleteAllCookies();
        loginAs("istek.gonderen", "parola123");
        driver.get(baseUrl() + "/dashboard?tab=people");
        By followPrivateBtn = By.cssSelector("form[action*='/users/gizli.sahip/follow'] button");
        safeClick(followPrivateBtn);
        waitUntilRemoved(followPrivateBtn);

        // Owner opens Takip İstekleri and accepts the request
        driver.manage().deleteAllCookies();
        loginAs("gizli.sahip", "parola123");
        driver.get(baseUrl() + "/dashboard?tab=requests");
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "istek.gonderen"));
        safeClick(By.cssSelector("form[action$='/accept'] button"));
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Bekleyen takip isteği yok"));
    }

    @Test
    void archiveRestoreAndDiscoverFilterSortPopoversFlow() throws Exception {
        authService.register("arsiv.user", "parola123", "parola123");
        authService.register("filtre.viewer", "parola123", "parola123");

        loginAs("arsiv.user", "parola123");
        driver.get(baseUrl() + "/dashboard?tab=all");

        Path sampleFile = Files.createTempFile("folio-arch-", ".txt");
        Files.writeString(sampleFile, "Arsiv ve filtre testi", StandardCharsets.UTF_8);
        try {
            wait.until(ExpectedConditions.elementToBeClickable(By.id("open-compose-btn"))).click();
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("noteTitle"))).sendKeys("Fizik Özeti");
            driver.findElement(By.id("noteCategory")).sendKeys("Fizik");
            new Select(driver.findElement(By.id("noteVisibility"))).selectByValue("PUBLIC");
            driver.findElement(By.id("noteContent")).sendKeys("Mekanik ve dalgalar.");
            driver.findElement(By.id("noteTags")).sendKeys("#fizik");
            driver.findElement(By.id("noteAttachment")).sendKeys(sampleFile.toAbsolutePath().toString());
            safeClick(By.cssSelector("#compose-modal button[type='submit']"));
            wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Fizik Özeti"));
            waitForFeedbackOverlayToDisappear();

            // Archive note -> verify in Archive tab -> restore back
            By archiveBtn = By.cssSelector("form[action$='/archive'] button");
            safeClick(archiveBtn);
            waitUntilRemoved(archiveBtn);
            assertFalse(driver.getPageSource().contains("Fizik Özeti"));

            driver.get(baseUrl() + "/dashboard?tab=archive");
            wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "Fizik Özeti"));
            safeClick(archiveBtn);
            waitUntilRemoved(archiveBtn);

            // Viewer opens Discover and uses Filter & Sort popovers
            driver.manage().deleteAllCookies();
            loginAs("filtre.viewer", "parola123");
            assertTrue(driver.getPageSource().contains("Fizik Özeti"));

            safeClick(By.cssSelector("[data-popover-target='popover-filter']"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("popover-filter")));
            safeClick(By.cssSelector("#popover-filter a[href*='cat=Fizik']"));
            wait.until(ExpectedConditions.urlContains("cat=Fizik"));
            assertTrue(driver.getPageSource().contains("Fizik Özeti"));

            safeClick(By.cssSelector("[data-popover-target='popover-sort']"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("popover-sort")));
            safeClick(By.cssSelector("#popover-sort a[href*='sort=likes']"));
            wait.until(ExpectedConditions.urlContains("sort=likes"));
            assertTrue(driver.getPageSource().contains("Fizik Özeti"));
        } finally {
            Files.deleteIfExists(sampleFile);
        }
    }
}
