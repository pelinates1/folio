# FOLİO – Fonksiyonel Gereksinimler ve Test Matrisi

## 1. Fonksiyonel Gereksinimler

| ID | Gereksinim | Açıklama |
|---|---|---|
| **FR-01** | Kullanıcı Kaydı ve Girişi | Kullanıcılar benzersiz kullanıcı adı ve şifre ile kayıt olup oturum açabilmelidir. |
| **FR-02** | Not ve Belge Oluşturma | Kullanıcılar başlık, içerik, etiket ve opsiyonel belge eki ile not oluşturabilmelidir. |
| **FR-03** | Kişisel (`PRIVATE`) Saklama | Kişisel olarak işaretlenen notlara yalnızca notu oluşturan kullanıcı erişebilmelidir. |
| **FR-04** | Grup İçi (`GROUP`) Paylaşım | Kullanıcılar çalışma grubu oluşturabilmeli, üye ekleyebilmeli ve bir notu yalnızca o grubun üyeleriyle paylaşabilmelidir. |
| **FR-05** | Herkese Açık (`PUBLIC`) Yayınlama | Herkese açık notlar giriş yapmayan kullanıcılar dahil herkes tarafından okunabilmeli; ancak yalnızca sahibi tarafından silinebilmeli/düzenlenebilmelidir. |
| **FR-06** | Not Arşivleme ve Arama | Kullanıcılar notları arşivleyebilmeli, arşivden çıkarabilmeli; başlık, etiket veya görünürlüğe göre filtreleyebilmelidir. |
| **FR-07** | Belge Yükleme Güvenliği | İzin verilmeyen dosya uzantıları veya boş dosyalar reddedilmelidir; dosya adı güvenli şekilde normalize edilmelidir. |

---

## 2. Test Katmanları Matrisi

| Test Seviyesi | Araçlar | Kapsam |
|---|---|---|
| **Unit Test** | JUnit 5, Mockito | `NoteAccessPolicy`, `NoteValidationService`, `GroupService` iş kuralları ve sınır durumları |
| **Integration Test** | `@SpringBootTest`, `MockMvc`, H2 | Kimlik doğrulama, REST API uç noktaları, JPA sorguları ve 403/404 yetki kontrolleri |
| **E2E Test** | Selenium WebDriver | Tarayıcı üzerinden kayıt ➔ giriş ➔ kişisel/grup/herkese açık not oluşturma ➔ arşivleme |
| **AI Agent Test** | LLM Tabanlı Test Ajanı | `docs/requirements.md` gereksinimlerini okuyup eksik senaryoları üretme, canlı API/uygulama üzerinde çalıştırma, hata loglarını analiz ederek raporlama |
