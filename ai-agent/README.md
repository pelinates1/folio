# FOLİO AI Agent Test Modülü

Bu modül, CI/CD pipeline'ının **5. Aşaması (AI Agent Test)** kapsamında çalışan yapay zekâ destekli test ajanıdır.

## Ne Yapar?
1. `docs/requirements.md` ve `src/test/java/` altındaki mevcut testleri analiz ederek eksik/kenar durum senaryolarını belirler.
2. Çalışan FOLİO web uygulaması üzerinde 8 dinamik güvenlik, doğrulama, kenar durum ve CRUD senaryosunu gerçek HTTP + CSRF oturumlarıyla çalıştırır.
3. Hata oluştuğunda uygulama loglarını inceleyip kök neden değerlendirmesi yapar ve **exit code 1** döndürerek CI/CD pipeline'ının **Deploy** aşamasına geçmesini engeller.
4. Sonuçları `ai-agent/reports/ai-test-report.md` ve `ai-agent/reports/ai-test-report.json` olarak raporlar.

## Desteklenen Ücretsiz LLM Sağlayıcıları
Ajan sırasıyla aşağıdaki sağlayıcıları otomatik algılar (ek Python paketi gerektirmez):
- **Google Gemini API (Ücretsiz):** `GEMINI_API_KEY` ortam değişkeni ile
- **Groq API (Ücretsiz):** `GROQ_API_KEY` ortam değişkeni ile
- **Yerel Ollama:** Bilgisayarda çalışan `http://localhost:11434` üzerinden (`OLLAMA_MODEL` opsiyonel)
- **Deterministik Statik Analiz Fallback:** Herhangi bir LLM anahtarı tanımlı değilse bile pipeline kırılmadan tüm dinamik testleri ve kapsam analizini tamamlar.

## Çalıştırma
```bash
python ai-agent/folio_test_agent.py --base-url http://localhost:8085
```
