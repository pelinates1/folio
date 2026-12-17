package com.folio.config;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import com.folio.model.User;
import com.folio.repository.NoteRepository;
import com.folio.repository.UserRepository;
import com.folio.service.FileStorageService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final NoteRepository noteRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;

    public DataInitializer(
            UserRepository userRepository,
            NoteRepository noteRepository,
            PasswordEncoder passwordEncoder,
            FileStorageService fileStorageService
    ) {
        this.userRepository = userRepository;
        this.noteRepository = noteRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
    }

    @Override
    public void run(String... args) {
        User zeynep = ensureDemoUser("zeynep.kaya", "Zeynep Kaya", false);
        User emre = ensureDemoUser("emre.demir", "Emre Demir", false);
        User mert = ensureDemoUser("mert.ozturk", "Mert Öztürk", false);
        User selin = ensureDemoUser("selin.yilmaz", "Selin Yılmaz", true);

        ensureDemoNote(
                zeynep,
                "Türev ve İntegral Vize Özeti",
                "Matematik",
                "Vize öncesi tüm temel türev kuralları, zincir kuralı ve belirli integral örnek çözümlerini tek dosyada topladım. Eksik gördüğünüz yerleri yazabilirsiniz.",
                "#matematik #vize #analiz",
                "turev_integral_ozet.txt",
                "FOLIO Ders Notu - Matematik\n\n1. Temel Turev Kurallari\n- (x^n)' = n * x^(n-1)\n- Zincir Kurali: (f(g(x)))' = f'(g(x)) * g'(x)\n\n2. Belirli Integral Uygulamalari\n- Alan hesabi ve degisken degistirme ornekleri.\n"
        );

        ensureDemoNote(
                emre,
                "JUnit 5 ve Selenium Test Rehberi",
                "Yazılım Testi",
                "Spring Boot projelerinde birim testleri için @ExtendWith(MockitoExtension.class), entegrasyon testleri için MockMvc ve uçtan uca tarayıcı otomasyonu için Headless Chrome kullanım özetleri.",
                "#java #junit #selenium #cicd",
                "junit5_selenium_rehberi.md",
                "# JUnit 5 & Selenium Test Rehberi\n\n## 1. Birim Testleri (Unit Test)\n- Mockito ile repository katmanini izole et.\n- Her servis metodunun basarili ve hatali senaryolarini dogrula.\n\n## 2. Entegrasyon Testleri\n- @SpringBootTest ve MockMvc ile HTTP endpointlerini test et.\n\n## 3. E2E Selenium\n- Headless Chrome ile gercek kullanici akislarini dogrula.\n"
        );

        ensureDemoNote(
                mert,
                "SQL Join ve İndeksleme Notları",
                "Veritabanı",
                "INNER JOIN, LEFT JOIN farkları, sorgu performansını artıran composite index kullanımı ve normalizasyon adımları (1NF, 2NF, 3NF).",
                "#sql #veritabani #backend",
                "sql_join_indeksleme.txt",
                "FOLIO Ders Notu - Veritabani Sistemleri\n\n1. JOIN Turleri\n- INNER JOIN: Yalnizca eslesen kayitlari dondurur.\n- LEFT JOIN: Sol tablodaki tum kayitlari ve eslesen sag kayitlari dondurur.\n\n2. Indeksleme\n- Sik filtrelenen kolonlarda B-Tree ve composite index kullanimi.\n\n3. Normalizasyon\n- 1NF: Atomik degerler\n- 2NF: Kismi bagimliligi kaldir\n- 3NF: Gecisli bagimliligi kaldir\n"
        );

        ensureDemoNote(
                selin,
                "Burs Başvuru Evrak Listesi",
                "Burs Belgeleri",
                "Öğrenci belgesi, transkript ve aile gelir belgesi hazırlama adımları (gizli hesap notu - yalnızca onaylı takipçiler görür).",
                "#burs #belgeler",
                "burs_basvuru_evraklari.txt",
                "FOLIO Belge Listesi - Burs Basvurusu\n\n1. E-Devlet Ogrenci Belgesi (PDF)\n2. Guncel Transkript\n3. Nufus Kayit Ornegi\n4. Aile Gelir Belgesi\n",
                NoteVisibility.PUBLIC
        );

        // Seed sample notes for local student user if they have no notes yet
        userRepository.findByUsernameLower("pelin.ates").ifPresent(pelin -> {
            if (noteRepository.findByOwnerIdAndArchivedFalseOrderByCreatedAtDesc(pelin.getId()).isEmpty()
                    && noteRepository.findByOwnerIdAndArchivedTrueOrderByUpdatedAtDesc(pelin.getId()).isEmpty()) {
                ensureDemoNote(
                        pelin,
                        "Algoritma Analizi Ders Notlarım",
                        "Algoritmalar",
                        "Big-O karmaşıklık analizi, dinamik programlama ve graf algoritmaları (BFS, DFS, Dijkstra) çalışma özetlerim.",
                        "#algoritma #final #ders",
                        "algoritma_analizi_ozet.txt",
                        "FOLIO Kisisel Not - Algoritma Analizi\n\n1. Big-O Notasyonu: O(1), O(log n), O(n), O(n log n), O(n^2)\n2. Graf Algoritmalari: BFS, DFS, Dijkstra\n3. Dinamik Programlama ornekleri\n",
                        NoteVisibility.PRIVATE
                );
                ensureDemoNote(
                        pelin,
                        "Yazılım Testi ve CI/CD Proje Planı",
                        "Yazılım Mühendisliği",
                        "Birim testleri, entegrasyon testleri, Selenium E2E ve AI Agent test aşamalarının pipeline akışı.",
                        "#cicd #test #folio",
                        "proje_plani.md",
                        "# FOLIO CI/CD Proje Plani\n\n- Code Commit\n- Unit Test (JUnit 5)\n- Integration Test (MockMvc)\n- E2E Test (Selenium)\n- AI Agent Test\n- Deploy\n",
                        NoteVisibility.PUBLIC
                );
            }
        });
    }

    private User ensureDemoUser(String username, String fullName, boolean privateAccount) {
        String lower = username.toLowerCase(Locale.ROOT);
        return userRepository.findByUsernameLower(lower).map(existing -> {
            if (existing.getFullName() == null || existing.getFullName().isBlank()) {
                existing.setFullName(fullName);
                return userRepository.save(existing);
            }
            return existing;
        }).orElseGet(() -> {
            User user = new User(username, lower, passwordEncoder.encode("demo1234"));
            user.setFullName(fullName);
            user.setPrivateAccount(privateAccount);
            return userRepository.save(user);
        });
    }

    private void ensureDemoNote(
            User owner,
            String title,
            String category,
            String content,
            String tags,
            String fileName,
            String fileContent
    ) {
        ensureDemoNote(owner, title, category, content, tags, fileName, fileContent, NoteVisibility.PUBLIC);
    }

    private void ensureDemoNote(
            User owner,
            String title,
            String category,
            String content,
            String tags,
            String fileName,
            String fileContent,
            NoteVisibility visibility
    ) {
        Note existing = noteRepository.findByOwnerIdAndArchivedFalseOrderByCreatedAtDesc(owner.getId()).stream()
                .filter(n -> title.equals(n.getTitle()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            if (existing.getAttachmentStoredName() == null && fileName != null) {
                FileStorageService.StoredFile stored = fileStorageService.storeTextSample(fileName, fileContent);
                existing.setAttachmentName(stored.originalName());
                existing.setAttachmentStoredName(stored.storedName());
                noteRepository.save(existing);
            }
            return;
        }

        FileStorageService.StoredFile attachment = fileStorageService.storeTextSample(fileName, fileContent);
        Note note = new Note();
        note.setOwner(owner);
        note.setTitle(title);
        note.setCategory(category);
        note.setContent(content);
        note.setTags(tags);
        note.setVisibility(visibility);
        note.setAttachmentName(attachment.originalName());
        note.setAttachmentStoredName(attachment.storedName());
        noteRepository.save(note);
    }
}
