# Prompt 01 – Proje İskeleti, Mimari Akış ve Gereksinim Tasarımı

## Kullanım Amacı
FOLİO projesinin başlangıç aşamasında; sistem mimarisini, veri modelini, erişim kontrolü akış şemalarını ve test katmanı gereksinimlerini oluşturmak için kullanılan başlangıç promptu.

---

## Verilen Prompt

```text
Proje Adı: FOLİO
Proje Tanımı: Not ve belgelerin kişisel, grup içi veya herkese açık olarak saklanıp paylaşılabildiği bulut tabanlı not arşiv ve paylaşım uygulaması.

Teknik ve Ders Gereksinimleri:
- Teknoloji yığını: Java 21, Spring Boot, JUnit 5, Selenium, GitHub Actions ve ücretsiz LLM API / yerel LLM destekli AI Test Agent.
- CI/CD Pipeline sırası:
  Code Commit -> Unit Test -> Integration Test -> E2E Test -> AI Agent Test -> Deploy
- Herhangi bir aşama başarısız olursa pipeline durmalı ve deploy yapılmamalıdır.

İlk Aşama Görevi:
1. Uygulamanın katmanlı mimarisini, erişim kontrolü akışını (PRIVATE / GROUP / PUBLIC), ER diyagramını ve CI/CD akışını Mermaid diyagramlarıyla `docs/architecture.md` dosyasında tasarla.
2. Fonksiyonel gereksinimleri (FR-01 .. FR-07) ve her gereksinimin hangi test katmanında (Unit, Integration, E2E, AI Agent) doğrulanacağını `docs/requirements.md` içinde tanımla.
3. Projeyi tek seferde değil, her özelliği ve test katmanını tamamladıkça adım adım commit/push edebileceğimiz temiz bir klasör ve `.gitignore` yapısıyla başlat.
```
