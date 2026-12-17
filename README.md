# FOLİO

[![FOLIO CI/CD & AI Agent Pipeline](https://github.com/pelinates1/folio/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/pelinates1/folio/actions/workflows/ci-cd.yml)

> **Not ve belgelerin kişisel, grup içi veya herkese açık olarak saklanıp paylaşılabildiği bulut tabanlı not arşiv ve paylaşım uygulaması.**

Bu proje, yazılım geliştirme yaşam döngüsünü uçtan uca otomatikleştiren çok katmanlı test (Unit, Integration, Selenium E2E, AI Agent) ve **GitHub Actions CI/CD** altyapısı ile birlikte geliştirilmiştir.

---

## CI/CD Pipeline Akışı

```mermaid
flowchart LR
    A[Code Commit] --> B[1. Unit Test - JUnit 5]
    B -->|Pass| C[2. Integration Test - SpringBootTest]
    B -->|Fail| X1[Stop Pipeline]
    C -->|Pass| D[3. E2E Test - Selenium]
    C -->|Fail| X2[Stop Pipeline]
    D -->|Pass| E[4. AI Agent Test - LLM]
    D -->|Fail| X3[Stop Pipeline]
    E -->|Pass| F[5. Deploy & Verify]
    E -->|Fail| X4[Stop Pipeline]
```

Herhangi bir test aşamasında hata oluşması durumunda pipeline otomatik olarak durdurulur ve uygulama deploy edilmez.

---

## Teknoloji Yığını

| Katman | Teknoloji |
|---|---|
| Backend & Web | Java 21, Spring Boot 3.3.4 (Web, Data JPA, Security, Thymeleaf, Actuator) |
| Veritabanı | H2 (Dosya tabanlı geliştirme / Bellek içi test) |
| Unit Test | JUnit 5, Mockito (`mvn test -Punit`) |
| Integration Test | Spring Boot Test, MockMvc (`mvn test -Pintegration`) |
| E2E Test | Selenium WebDriver + Headless Chrome (`mvn test -Pe2e`) |
| AI Agent Test | Python 3 + Multi-LLM Client (Gemini / Groq / Ollama + Fallback) |
| CI/CD & Paketleme | GitHub Actions (`.github/workflows/ci-cd.yml`) & Docker (`Dockerfile`) |

---

## Yerel Çalıştırma ve Test Komutları

```bash
# Uygulamayı başlat (http://localhost:8085)
mvn spring-boot:run

# 1. Birim Testleri (Unit Test)
mvn test -Punit

# 2. Entegrasyon Testleri (Integration Test)
mvn test -Pintegration

# 3. Uçtan Uca Tarayıcı Testleri (Selenium E2E - Headless Chrome)
mvn test -Pe2e

# 4. AI Agent Testleri (uygulama 8085 portunda çalışırken)
python ai-agent/folio_test_agent.py --base-url http://localhost:8085

# Docker ile çalıştırma
docker build -t folio .
docker run -p 8085:8085 folio
```

---

## Proje Dokümantasyonu ve Prompt Kayıtları

- [Sistem Mimarisi ve Akış Diyagramları](docs/architecture.md)
- [Fonksiyonel Gereksinimler ve Test Matrisi](docs/requirements.md)
- [AI Agent Test Modülü Dokümantasyonu](ai-agent/README.md)
- [AI Geliştirme ve Test Prompt Arşivi](prompts/README.md)
