# FOLİO – Fonksiyonel Gereksinimler ve Test Matrisi

## 1. Fonksiyonel Gereksinimler

| ID | Gereksinim | Açıklama |
|---|---|---|
| **FR-01** | Kullanıcı Kaydı ve Girişi | Kullanıcılar benzersiz kullanıcı adı ve şifre ile kayıt olup oturum açabilmelidir. |
| **FR-02** | Not Oluşturma ve Otomatik `#` Etiket | Kullanıcılar başlık, içerik, kategori/ders, otomatik `#` ön ekli etiketler ve opsiyonel dosya eki ile not oluşturup düzenleyebilmelidir. |
| **FR-03** | Kişisel (`PRIVATE`) Saklama | Kişisel olarak işaretlenen notlara yalnızca notu oluşturan kullanıcı erişebilmelidir. |
| **FR-04** | Çalışma Grupları ve Grup İçi (`GROUP`) Paylaşım | Kullanıcılar çalışma grubu oluşturabilmeli, canlı arama ile aynı anda birden fazla üye ekleyebilmeli ve grup içi not paylaşabilmelidir. |
| **FR-05** | Herkese Açık (`PUBLIC`) Yayınlama ve Ana Sayfa | Herkese açık notlar Ana Sayfa (*Keşfet · Takip Edilenler · Takip Edebileceğin Kişiler*) üzerinden görüntülenebilmeli, beğenilebilmeli ve kaydedilebilmelidir. |
| **FR-06** | Arşivleme, Silme, Arama ve Sıralama | Kullanıcılar notları arşive kaldırıp çıkarabilmeli veya kalıcı olarak silebilmeli; başlık, kategori, etiket ve tarihe göre arama/filtreleme/sıralama yapabilmelidir. |
| **FR-07** | Belge Yükleme Güvenliği ve Belgelerim Kasası | Öğrenci belgesi, sertifika ve iş belgeleri ayrı **Belgelerim** kasasında saklanabilmeli, profilde herkese açık paylaşılabilmeli veya kullanıcılara gönderilebilmelidir; tehlikeli dosya uzantıları engellenmelidir. |
| **FR-08** | Doğrudan Mesajlaşma | Kullanıcılar birbirleriyle doğrudan mesajlaşabilmeli; `+` menüsünden hem bilgisayardan dosya yükleyip hem de Belgelerim kasasından belge seçip gönderebilmelidir. |
| **FR-09** | Profilim, Ayarlar ve Gizli Hesap | **Profilim** (`/users/{kullaniciadi}`) ve **Ayarlar** (`/profile`) sayfaları ayrı olmalı; gerçek resim dosyası doğrulaması, aynı şifre engeli, Gizli Hesap ve takip isteği onaylama desteklenmelidir. |
| **FR-10** | Yardım Merkezi | `/yardim` sayfasında canlı arama, kategori filtreleri ve açılır-kapanır SSS ile güncel kullanım rehberi sunulmalıdır. |

---

## 2. Test Katmanları Matrisi

| Test Seviyesi | Araçlar | Kapsam |
|---|---|---|
| **Unit Test** | JUnit 5, Mockito | `AuthServiceTest`, `FileStorageServiceTest`, `GroupAndFollowUnitTest`, `NoteAccessPolicyTest` |
| **Integration Test** | `@SpringBootTest`, `MockMvc`, H2 | `AuthIntegrationTest`, `NoteAndSocialIntegrationTest`, `NoteTagNormalizationIntegrationTest`, `DocumentIntegrationTest`, `MessageIntegrationTest`, `GroupIntegrationTest`, `FolioApplicationTests` |
| **E2E Test** | Selenium WebDriver (Headless Chrome) | `FolioSeleniumE2ETest` — kayıt ➔ giriş ➔ not oluşturma/düzenleme/arşivleme/silme ➔ belge yükleme ➔ çalışma grubu ve gizli hesap takip isteği akışı |
| **AI Agent Test** | Python 3 + Multi-LLM Client | `ai-agent/folio_test_agent.py` — `docs/requirements.md` gereksinim analizi, 8 dinamik güvenlik/uçtan uca senaryo, log analizi ve Markdown/JSON raporlama |
