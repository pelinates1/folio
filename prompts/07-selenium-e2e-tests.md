# Prompt 07 – Eksik Birim/Entegrasyon Testleri ve Selenium E2E Tarayıcı Testleri

```text
Şimdi projenin Selenium E2E test aşamasını ekleyelim, ayrıca daha önce eksik kalan çalışma grupları ve takip servisi için de birim ve entegrasyon testlerini tamamlayalım ki hiçbir özellik testsiz kalmasın. pom.xml içine Selenium bağımlılığını koy ve testleri unit, integration ve e2e şeklinde etiketleyip profillere ayır ki CI/CD pipeline'da her aşama ayrı ayrı çalışıp raporlanabilsin.

Headless Chrome ile gerçek kullanıcı akışlarını uçtan uca test eden Selenium testleri yaz:
1. Ana sayfadan kayıt olma ve yeni hesapla giriş yapıp Keşfet / Takip Edilenler / Takip Edebileceğin Kişiler ekranını doğrulama.
2. Notlarım'da + penceresiyle dosya ekli yeni not oluşturma, Düzenle ekranında değişiklik yapmadan kaydedince uyarıyı doğrulama, notu güncelleyip kırmızı üst çizgili silme penceresinden silme.
3. Profilde Ad Soyad güncelleme, başka bir kullanıcının Keşfet'te notu görmesi, beğenip kaydetmesi (Beğendiklerim / Kaydedilenler doğrulaması) ve Takip Edebileceğin Kişiler'den takip edince listeden kalkması.
4. Gizli hesap açma, çalışma grubu kurup üye ekleme, takip isteği gönderme ve Takip İstekleri sayfasından onaylama.
5. Notu arşivleme, Arşiv sayfasından geri alma ve Keşfet'te Filtrele & Sırala açılır menülerini test etme.

Tüm unit, integration ve e2e profillerini çalıştırıp geçtiğini doğrula.
```
