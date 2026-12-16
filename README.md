# FOLİO

> **Not ve belgelerin kişisel, grup içi veya herkese açık olarak saklanıp paylaşılabildiği bulut tabanlı not arşiv ve paylaşım uygulaması.**

Bu proje, yazılım geliştirme yaşam döngüsünü uçtan uca otomatikleştiren çok katmanlı test ve **CI/CD + AI Agent Test** altyapısı ile birlikte geliştirilmektedir.

---

## CI/CD Pipeline Akışı

```mermaid
flowchart LR
    A[Code Commit] --> B[Unit Test - JUnit 5]
    B -->|Pass| C[Integration Test - SpringBootTest]
    B -->|Fail| X1[Stop Pipeline]
    C -->|Pass| D[E2E Test - Selenium]
    C -->|Fail| X2[Stop Pipeline]
    D -->|Pass| E[AI Agent Test - LLM]
    D -->|Fail| X3[Stop Pipeline]
    E -->|Pass| F[Deploy & Verify]
    E -->|Fail| X4[Stop Pipeline]
```

Herhangi bir test aşamasında hata oluşması durumunda pipeline durdurulur ve uygulama deploy edilmez.

---

## Teknoloji Yığını

| Katman | Teknoloji |
|---|---|
| Backend & Web | Java 21, Spring Boot 3 (Web, Data JPA, Security, Thymeleaf) |
| Veritabanı | H2 (Geliştirme / Test), PostgreSQL (Canlı) |
| Unit Test | JUnit 5, Mockito |
| Integration Test | Spring Boot Test, MockMvc |
| E2E Test | Selenium WebDriver (Headless Chrome) |
| AI Agent Test | Python / LLM API (Gemini / Groq / Ollama) |
| CI/CD | GitHub Actions |

---

## Proje Dokümantasyonu ve Prompt Kayıtları

- [Sistem Mimarisi ve Akış Diyagramları](docs/architecture.md)
- [Fonksiyonel Gereksinimler ve Test Matrisi](docs/requirements.md)
- [AI Geliştirme ve Test Prompt Arşivi](prompts/README.md)
