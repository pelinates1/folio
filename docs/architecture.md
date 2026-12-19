# FOLİO – Sistem Mimarisi ve Akış Diyagramları

Bu doküman, FOLİO uygulamasının katmanlı mimarisini, veri modelini, görünürlük/yetkilendirme akışını ve uçtan uca CI/CD + AI Agent Test sürecini görselleştirir.

---

## 1. Uygulama Katman Mimarisi

```mermaid
flowchart TD
    UI[Web Arayüzü - Thymeleaf / HTML / CSS / JS] --> CTRL[Web & REST Controllers]
    API[REST API İstemcileri / AI Agent] --> CTRL
    CTRL --> SEC[Spring Security - Kimlik Doğrulama & CSRF]
    SEC --> SRV[Service Katmanı - Note / Document / Message / Group / Follow / Auth]
    SRV --> REPO[Spring Data JPA Repositories]
    SRV --> STOR[FileStorageService - Belge & Avatar Depolama]
    REPO --> DB[(H2 Veritabanı)]
```

---

## 2. Not Görünürlük ve Erişim Kontrolü Akışı

FOLİO üzerinde her not üç erişim seviyesinden birine sahiptir:
- `PRIVATE` (Kişisel): Yalnızca not sahibi görüntüleyebilir ve düzenleyebilir.
- `GROUP` (Grup İçi): Not sahibi ve ilgili çalışma grubunun üyeleri erişebilir.
- `PUBLIC` (Herkese Açık): Herkese açık hesaplarda tüm kullanıcılar, Gizli Hesaplarda ise onaylı takipçiler okuyabilir; yalnızca sahibi düzenleyebilir/arşivleyebilir/silebilir.

```mermaid
flowchart TD
    REQ[Not Görüntüleme İsteği] --> VIS{Görünürlük Tipi?}
    VIS -->|PUBLIC| PRIV{Sahip Hesabı Gizli mi?}
    PRIV -->|Hayır| ALLOW[Erişime İzin Ver - Salt Okunur]
    PRIV -->|Evet| FOL{Onaylı Takipçi veya Sahip mi?}
    FOL -->|Evet| ALLOW
    FOL -->|Hayır| DENY[403 Forbidden]
    VIS -->|PRIVATE| OWN{İstek Sahibi == Not Sahibi?}
    OWN -->|Evet| ALLOW_EDIT[Tam Erişim Ver]
    OWN -->|Hayır| DENY
    VIS -->|GROUP| MEM{Kullanıcı Grup Üyesi veya Sahip mi?}
    MEM -->|Evet| ALLOW_GRP[Grup Erişimi Ver]
    MEM -->|Hayır| DENY
```

---

## 3. Veri Modeli (ER Diyagramı)

```mermaid
erDiagram
    USER ||--o{ NOTE : owns
    USER ||--o{ DOCUMENT : uploads
    USER ||--o{ MESSAGE : sends_or_receives
    USER ||--o{ FOLLOW : follows
    USER ||--o{ GROUP_MEMBER : joins
    STUDY_GROUP ||--o{ GROUP_MEMBER : contains
    STUDY_GROUP ||--o{ NOTE : shares

    USER {
        Long id PK
        String username UK
        String fullName
        String passwordHash
        String avatarFilename
        Boolean privateAccount
        LocalDateTime createdAt
    }

    STUDY_GROUP {
        Long id PK
        String name
        String description
        Long ownerId FK
        LocalDateTime createdAt
    }

    GROUP_MEMBER {
        Long id PK
        Long groupId FK
        Long userId FK
        String role
    }

    NOTE {
        Long id PK
        String title
        String category
        Text content
        String visibility
        Boolean archived
        String tags
        String attachmentName
        String attachmentPath
        Long ownerId FK
        Long groupId FK
        LocalDateTime updatedAt
    }

    DOCUMENT {
        Long id PK
        String title
        String category
        String visibility
        String originalFilename
        String storedFilename
        Long ownerId FK
        LocalDateTime createdAt
    }

    MESSAGE {
        Long id PK
        Long senderId FK
        Long recipientId FK
        Text content
        Long documentId FK
        String attachmentName
        LocalDateTime createdAt
    }

    FOLLOW {
        Long id PK
        Long followerId FK
        Long followingId FK
        String status
    }
```

---

## 4. Uçtan Uca CI/CD ve AI Agent Test Akışı

```mermaid
sequenceDiagram
    participant Dev as Geliştirici
    participant GH as GitHub Repo
    participant CI as GitHub Actions
    participant Tests as JUnit + Integration + Selenium
    participant AI as AI Test Agent (Python)
    participant Prod as Deploy & Verify

    Dev->>GH: git push (main)
    GH->>CI: Pipeline Tetiklenir
    CI->>Tests: 1. Unit Test (JUnit 5)
    Tests-->>CI: Başarılı
    CI->>Tests: 2. Integration Test (MockMvc + H2)
    Tests-->>CI: Başarılı
    CI->>Tests: 3. E2E Test (Selenium Headless Chrome)
    Tests-->>CI: Başarılı
    CI->>AI: 4. Gereksinimler + Test Sonuçları + Canlı Uygulama
    AI->>AI: 8 Dinamik Senaryo Çalıştır, Log Analiz Et, Raporla
    AI-->>CI: Kritik Hata Yok & Rapor Üretildi
    CI->>Prod: 5. Build & Package + Health Check
```
