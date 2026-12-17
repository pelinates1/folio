# Prompt 08 – AI Agent Test Aşaması (Yapay Zekâ Destekli Test Ajanı)

```text
Şimdi projenin AI Agent Test aşamasını yapalım. Python ile dış kütüphane gerektirmeyen bir test ajanı yaz (ai-agent klasöründe). Hem ücretsiz LLM API'leri (Gemini API, Groq API) hem de yerel çalışan Ollama'yı desteklesin; API anahtarı yoksa da statik analizle kırılmadan çalışmaya devam etsin.

AI Agent şunları yapsın:
1. docs/requirements.md dosyasını ve src/test/java altındaki mevcut testleri okuyup eksik veya güçlendirilmesi gereken kenar durum test senaryolarını analiz etsin.
2. Çalışan FOLİO uygulaması üzerinde gerçek HTTP + CSRF oturumlarıyla dinamik test senaryoları çalıştırsın (sağlık kontrolü, yetkisiz erişim engeli, şifre tekrarı doğrulama, zararlı .exe dosya yükleme engeli, not ekleme/düzenleme/silme, var olmayan profil 404 ve geçersiz sekme dayanıklılığı, profilde başkasının kullanıcı adını alma engeli).
3. Hata olursa logları inceleyip kök neden analizi yapsın ve CI/CD pipeline'ı durdurmak için hata kodu (exit code 1) döndürsün.
4. Sonuçları Markdown ve JSON raporu olarak kaydetsin.

Canlı çalışan uygulama üstünde ajanı çalıştırıp tüm senaryoların geçtiğini doğrula.
```
