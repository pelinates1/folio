"""
FOLIO AI-Assisted Test Agent (CI/CD Stage 5)

Responsibilities:
1. Analyze functional requirements (docs/requirements.md) and existing Java tests.
2. Identify potential test coverage gaps & edge cases using an LLM (Gemini / Groq / local Ollama, with deterministic fallback).
3. Execute dynamic end-to-end HTTP, CSRF, security, and edge-case test scenarios against the live FOLIO web application.
4. Analyze application logs on failures for root-cause insights.
5. Generate structured Markdown and JSON reports and fail the CI/CD pipeline (exit code 1) if any critical check fails.
"""

from __future__ import annotations

import argparse
import http.cookiejar
import json
import os
import random
import re
import string
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Tuple

from llm_client import LLMClient, LLMResult


@dataclass
class ScenarioResult:
    id: str
    name: str
    category: str
    passed: bool
    duration_ms: int
    details: str


class FolioHttpSession:
    """Minimal stateful HTTP client with cookie jar, CSRF extraction, and multipart upload."""

    def __init__(self, base_url: str) -> None:
        self.base_url = base_url.rstrip("/")
        self.cookie_jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookie_jar))

    def get(self, path: str) -> Tuple[int, str, str]:
        url = self.base_url + path
        req = urllib.request.Request(url, method="GET")
        try:
            with self.opener.open(req, timeout=10) as resp:
                return resp.getcode(), resp.geturl(), resp.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as err:
            return err.code, err.geturl(), err.read().decode("utf-8", errors="replace")

    def extract_csrf(self, html: str) -> str:
        match = re.search(r'name="_csrf"\s+value="([^"]+)"', html)
        if match:
            return match.group(1)
        match = re.search(r'value="([^"]+)"\s+name="_csrf"', html)
        return match.group(1) if match else ""

    def post_form(self, path: str, fields: Dict[str, str]) -> Tuple[int, str, str]:
        url = self.base_url + path
        encoded = urllib.parse.urlencode(fields).encode("utf-8")
        req = urllib.request.Request(
            url,
            data=encoded,
            headers={"Content-Type": "application/x-www-form-urlencoded"},
            method="POST",
        )
        try:
            with self.opener.open(req, timeout=10) as resp:
                return resp.getcode(), resp.geturl(), resp.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as err:
            return err.code, err.geturl(), err.read().decode("utf-8", errors="replace")

    def post_multipart(
        self,
        path: str,
        fields: Dict[str, str],
        file_field: str,
        filename: str,
        file_bytes: bytes,
        content_type: str = "application/octet-stream",
    ) -> Tuple[int, str, str]:
        boundary = "----FolioAIAgentBoundary" + "".join(random.choices(string.ascii_letters + string.digits, k=12))
        parts: List[bytes] = []
        for k, v in fields.items():
            parts.append(
                f"--{boundary}\r\n"
                f'Content-Disposition: form-data; name="{k}"\r\n\r\n'
                f"{v}\r\n".encode("utf-8")
            )
        parts.append(
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{file_field}"; filename="{filename}"\r\n'
            f"Content-Type: {content_type}\r\n\r\n".encode("utf-8")
            + file_bytes
            + b"\r\n"
        )
        parts.append(f"--{boundary}--\r\n".encode("utf-8"))
        body = b"".join(parts)

        req = urllib.request.Request(
            self.base_url + path,
            data=body,
            headers={"Content-Type": f"multipart/form-data; boundary={boundary}"},
            method="POST",
        )
        try:
            with self.opener.open(req, timeout=10) as resp:
                return resp.getcode(), resp.geturl(), resp.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as err:
            return err.code, err.geturl(), err.read().decode("utf-8", errors="replace")


def collect_project_context(repo_root: Path) -> Tuple[str, List[str]]:
    req_path = repo_root / "docs" / "requirements.md"
    requirements_text = req_path.read_text(encoding="utf-8", errors="replace") if req_path.exists() else ""

    test_methods: List[str] = []
    test_root = repo_root / "src" / "test" / "java"
    if test_root.exists():
        for java_file in sorted(test_root.rglob("*.java")):
            src = java_file.read_text(encoding="utf-8", errors="replace")
            methods = re.findall(r"@Test\s+(?:@\w+(?:\([^)]*\))?\s+)*void\s+(\w+)\s*\(", src)
            for m in methods:
                test_methods.append(f"{java_file.stem}.{m}")
    return requirements_text, test_methods


def analyze_requirements_and_gaps(llm: LLMClient, requirements: str, test_methods: List[str]) -> LLMResult:
    system_prompt = (
        "Sen FOLIO web uygulamasi icin calisan kisa ve net bir QA AI Test Ajanisin. "
        "Turkce yanit ver. Gereksinimleri ve mevcut testleri inceleyip 4-5 maddede "
        "oncelikli kenar durum / guvenlik test onerilerini listele."
    )
    user_prompt = (
        f"Gereksinimler (ozet):\n{requirements[:2500]}\n\n"
        f"Mevcut test metotlari ({len(test_methods)} adet):\n"
        + "\n".join(f"- {m}" for m in test_methods)
        + "\n\nEksik veya guclendirilmesi gereken kritik kenar durum test senaryolarini listele."
    )
    fallback = (
        f"- Toplam {len(test_methods)} mevcut otomatik test metodu tarandi.\n"
        "- Oturumsuz kullanicilarin korumali sayfalara (/dashboard, /profile) erisiminin engellenmesi dogrulanmali.\n"
        "- Desteklenmeyen / tehlikeli dosya uzantilarinin (.exe, .sh) yuklenememesi canli ortamda kontrol edilmeli.\n"
        "- Gecersiz tab parametresi (?tab=invalid) ve mevcut olmayan kullanici profili (/users/...) icin 500 hatasi uretilmemeli.\n"
        "- Kullanici adi degisikliginde benzersizlik (unique) kisitinin diger hesaplari korudugu dogrulanmali."
    )
    return llm.complete(system_prompt, user_prompt, fallback)


def analyze_failure_logs(llm: LLMClient, failures: List[ScenarioResult], log_file: Optional[Path]) -> str:
    if not failures:
        return "Tum dinamik AI Agent test senaryolari basariyla gecti; kritik hata veya istisna tespit edilmedi."

    log_excerpt = ""
    if log_file and log_file.exists():
        lines = log_file.read_text(encoding="utf-8", errors="replace").splitlines()
        error_lines = [ln for ln in lines if any(k in ln for k in ("ERROR", "Exception", "Caused by", "WARN"))]
        log_excerpt = "\n".join(error_lines[-30:])

    summary = "\n".join(f"- {f.id} ({f.name}): {f.details}" for f in failures)
    fallback = (
        "Basarisiz senaryolar tespit edildi:\n"
        + summary
        + ("\n\nIlgili log ozeti:\n" + log_excerpt if log_excerpt else "")
    )
    result = llm.complete(
        "Sen bir CI/CD hata kok neden analisti AI Ajanisin. Kisa ve net Turkce kok neden analizi yap.",
        f"Basarisiz testler:\n{summary}\n\nUygulama loglari:\n{log_excerpt[:2500]}",
        fallback,
    )
    return result.content


def run_scenario(
    scenario_id: str,
    name: str,
    category: str,
    fn,
) -> ScenarioResult:
    start = time.perf_counter()
    try:
        passed, details = fn()
    except Exception as exc:
        passed = False
        details = f"Beklenmeyen istisna: {type(exc).__name__}: {exc}"
    elapsed = int((time.perf_counter() - start) * 1000)
    return ScenarioResult(scenario_id, name, category, passed, elapsed, details)


def execute_dynamic_scenarios(base_url: str) -> List[ScenarioResult]:
    results: List[ScenarioResult] = []
    suffix = "".join(random.choices(string.ascii_lowercase + string.digits, k=6))
    user_a = f"ai_user_{suffix}"
    user_b = f"ai_peer_{suffix}"
    password = "AiTestPassword1!"

    # AI-01: Health & public pages
    def test_health_and_public():
        s = FolioHttpSession(base_url)
        code, _, body = s.get("/api/health")
        if code != 200 or '"UP"' not in body:
            return False, f"/api/health beklenmeyen yanit: HTTP {code}"
        for path in ("/", "/yardim", "/kosullar"):
            c, _, _ = s.get(path)
            if c != 200:
                return False, f"{path} HTTP {c} dondurdu"
        return True, "/api/health UP ve kamusal sayfalar HTTP 200 dondurdu."

    results.append(run_scenario("AI-01", "Saglik ve Kamusal Sayfalar", "Availability", test_health_and_public))

    # AI-02: Unauthenticated access protection
    def test_unauthenticated_redirect():
        s = FolioHttpSession(base_url)
        for protected in ("/dashboard", "/profile"):
            code, final_url, _ = s.get(protected)
            if code != 200 or "/login" not in final_url:
                return False, f"{protected} oturumsuz erisimde /login yonlendirmesi yapmadi ({final_url}, HTTP {code})"
        return True, "Korumali endpointler (/dashboard, /profile) oturumsuz erisimi /login sayfasina yonlendirdi."

    results.append(run_scenario("AI-02", "Yetkisiz Erisim Korumasi", "Security", test_unauthenticated_redirect))

    # AI-03: Invalid registration validation
    def test_invalid_registration():
        s = FolioHttpSession(base_url)
        _, _, reg_html = s.get("/register")
        csrf = s.extract_csrf(reg_html)
        if not csrf:
            return False, "/register sayfasinda CSRF token bulunamadi."
        code, final_url, body = s.post_form(
            "/register",
            {
                "_csrf": csrf,
                "username": f"bad_{suffix}",
                "password": "password1",
                "confirmPassword": "password2",
            },
        )
        if "/login?registered=true" in final_url:
            return False, "Eslesmeyen sifrelerle kayit engellenmedi!"
        if "eşleşmiyor" not in body and code == 200:
            return False, "Eslesmeyen sifre uyarisi donmedi."
        return True, "Eslesmeyen sifre tekrari sunucu tarafinda reddedildi."

    results.append(run_scenario("AI-03", "Gecersiz Kayit ve Sifre Dogrulama", "Validation", test_invalid_registration))

    # AI-04: Dynamic registration & login
    session_a = FolioHttpSession(base_url)

    def test_register_and_login():
        _, _, reg_html = session_a.get("/register")
        csrf = session_a.extract_csrf(reg_html)
        code, final_url, _ = session_a.post_form(
            "/register",
            {
                "_csrf": csrf,
                "username": user_a,
                "password": password,
                "confirmPassword": password,
            },
        )
        if "/login?registered=true" not in final_url:
            return False, f"Kayit sonrasi beklenen yonlendirme olmadi: {final_url} (HTTP {code})"

        _, _, login_html = session_a.get("/login")
        login_csrf = session_a.extract_csrf(login_html)
        code2, final_url2, dash_body = session_a.post_form(
            "/login",
            {"_csrf": login_csrf, "username": user_a, "password": password},
        )
        if "/dashboard" not in final_url2 or code2 != 200 or "Ana Sayfa" not in dash_body:
            return False, f"Giris basarisiz: {final_url2} (HTTP {code2})"
        return True, f"Dinamik kullanici (@{user_a}) kayit oldu ve /dashboard oturumu acildi."

    results.append(run_scenario("AI-04", "Dinamik Kayit ve Giris Akisi", "Functional", test_register_and_login))

    # AI-05: Dangerous file extension rejection (.exe)
    def test_dangerous_extension_blocked():
        _, _, dash_html = session_a.get("/dashboard?tab=all")
        csrf = session_a.extract_csrf(dash_html)
        code, _, body = session_a.post_multipart(
            "/notes",
            {
                "_csrf": csrf,
                "title": "Zararli Dosya Testi",
                "category": "Guvenlik",
                "content": "Exe yukleme denemesi",
                "tags": "#test",
                "visibility": "PRIVATE",
                "returnTab": "all",
            },
            file_field="attachment",
            filename="virus.exe",
            file_bytes=b"MZ-fake-binary",
        )
        if code >= 500:
            return False, f".exe yuklemesi sunucu hatasi (HTTP {code}) urettti."
        if "Zararli Dosya Testi" in body:
            return False, ".exe uzantili dosya engellenmedi ve not kaydedildi!"
        return True, "Izin verilmeyen .exe dosya uzantisi guvenli sekilde reddedildi."

    results.append(run_scenario("AI-05", "Zararli Dosya Uzantisi Engelleme", "Security", test_dangerous_extension_blocked))

    # AI-06: Valid note create -> edit -> delete lifecycle
    def test_note_crud_lifecycle():
        _, _, dash_html = session_a.get("/dashboard?tab=all")
        csrf = session_a.extract_csrf(dash_html)
        note_title = f"AI Agent Notu {suffix}"
        updated_title = f"AI Agent Guncel {suffix}"

        code, _, body = session_a.post_multipart(
            "/notes",
            {
                "_csrf": csrf,
                "title": note_title,
                "category": "Test Otomasyonu",
                "content": "AI Agent tarafindan olusturulan test notu.",
                "tags": "#ai #test",
                "visibility": "PRIVATE",
                "returnTab": "all",
            },
            file_field="attachment",
            filename="ai_sample.txt",
            file_bytes=b"FOLIO AI Agent sample attachment",
            content_type="text/plain",
        )
        if code != 200 or note_title not in body:
            return False, f"Not olusturma basarisiz (HTTP {code})."

        match = re.search(r'data-id="(\d+)"\s+data-title="' + re.escape(note_title) + '"', body)
        if not match:
            return False, "Olusturulan notun ID degeri DOM icinde bulunamadi."
        note_id = match.group(1)

        csrf2 = session_a.extract_csrf(body)
        code_e, _, body_e = session_a.post_form(
            f"/notes/{note_id}/edit",
            {
                "_csrf": csrf2,
                "title": updated_title,
                "category": "Test Otomasyonu",
                "content": "Guncellenmis icerik.",
                "tags": "#ai #updated",
                "visibility": "PRIVATE",
                "returnTab": "all",
            },
        )
        if code_e != 200 or updated_title not in body_e:
            return False, f"Not duzenleme basarisiz (HTTP {code_e})."

        csrf3 = session_a.extract_csrf(body_e)
        code_d, _, body_d = session_a.post_form(
            f"/notes/{note_id}/delete",
            {"_csrf": csrf3, "returnTab": "all"},
        )
        if code_d != 200 or updated_title in body_d:
            return False, f"Not silme basarisiz (HTTP {code_d})."

        return True, f"Not olusturma, duzenleme ve silme yasam dongusu (id={note_id}) dogrulandi."

    results.append(run_scenario("AI-06", "Not Olusturma, Duzenleme ve Silme", "Functional", test_note_crud_lifecycle))

    # AI-07: Edge cases (404 profile & invalid tab resilience)
    def test_edge_cases():
        code_404, _, _ = session_a.get(f"/users/olmayan_kullanici_{suffix}")
        if code_404 != 404:
            return False, f"Var olmayan profil icin 404 beklenirken HTTP {code_404} dondu."

        code_tab, _, body_tab = session_a.get("/dashboard?tab=gecersiz_sekme_xyz")
        if code_tab != 200 or "Ana Sayfa" not in body_tab:
            return False, f"Gecersiz sekme parametresi guvenli sekilde varsayilana donmedi (HTTP {code_tab})."

        return True, "Var olmayan profil (HTTP 404) ve gecersiz sekme parametresi (HTTP 200 fallback) dogru islendi."

    results.append(run_scenario("AI-07", "Kenar Durum ve Hata Dayanikliligi", "Resilience", test_edge_cases))

    # AI-08: Unique username constraint on profile update
    def test_unique_username_on_profile():
        session_b = FolioHttpSession(base_url)
        _, _, reg_html = session_b.get("/register")
        csrf_b = session_b.extract_csrf(reg_html)
        session_b.post_form(
            "/register",
            {"_csrf": csrf_b, "username": user_b, "password": password, "confirmPassword": password},
        )

        _, _, prof_html = session_a.get("/profile")
        csrf_p = session_a.extract_csrf(prof_html)
        code_p, _, body_p = session_a.post_form(
            "/profile/info",
            {"_csrf": csrf_p, "fullName": "AI Test Kullanicisi", "username": user_b},
        )
        if code_p != 200 or "başka bir kullanıcı tarafından kullanılıyor" not in body_p:
            return False, "Baskasina ait kullanici adinin alinmasi engellenmedi!"
        return True, f"Baskasina ait @{user_b} kullanici adina gecis engellendi."

    results.append(run_scenario("AI-08", "Profil Benzersiz Kullanici Adi Korumasi", "Security", test_unique_username_on_profile))

    return results


def write_reports(
    report_dir: Path,
    base_url: str,
    gap_analysis: LLMResult,
    results: List[ScenarioResult],
    root_cause: str,
) -> Tuple[Path, Path]:
    report_dir.mkdir(parents=True, exist_ok=True)
    md_path = report_dir / "ai-test-report.md"
    json_path = report_dir / "ai-test-report.json"

    passed_count = sum(1 for r in results if r.passed)
    failed_count = len(results) - passed_count
    timestamp = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")

    md_lines = [
        "# FOLIO AI Agent Test Raporu",
        "",
        f"- **Tarih:** {timestamp}",
        f"- **Hedef Uygulama:** `{base_url}`",
        f"- **AI Sağlayıcı / Model:** `{gap_analysis.provider}` (`{gap_analysis.model}`)",
        f"- **Sonuç Özeti:** **{passed_count}/{len(results)} geçti**, **{failed_count} başarısız**",
        "",
        "## 1. Gereksinim ve Test Kapsamı Analizi (AI Agent)",
        "",
        gap_analysis.content,
        "",
        "## 2. Çalıştırılan Dinamik Test Senaryoları",
        "",
        "| ID | Senaryo | Kategori | Durum | Süre (ms) | Açıklama |",
        "| --- | --- | --- | --- | ---: | --- |",
    ]
    for r in results:
        status_badge = "PASS" if r.passed else "FAIL"
        md_lines.append(f"| `{r.id}` | {r.name} | {r.category} | **{status_badge}** | {r.duration_ms} | {r.details} |")

    md_lines.extend(
        [
            "",
            "## 3. Hata ve Log Kök Neden Değerlendirmesi",
            "",
            root_cause,
            "",
        ]
    )

    md_path.write_text("\n".join(md_lines), encoding="utf-8")

    payload = {
        "timestamp": timestamp,
        "baseUrl": base_url,
        "provider": gap_analysis.provider,
        "model": gap_analysis.model,
        "liveLlm": gap_analysis.live_llm,
        "total": len(results),
        "passed": passed_count,
        "failed": failed_count,
        "gapAnalysis": gap_analysis.content,
        "rootCauseAnalysis": root_cause,
        "scenarios": [asdict(r) for r in results],
    }
    json_path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    return md_path, json_path


def main() -> int:
    parser = argparse.ArgumentParser(description="FOLIO AI-Assisted Test Agent")
    parser.add_argument("--base-url", default=os.getenv("FOLIO_BASE_URL", "http://localhost:8085"))
    parser.add_argument("--repo-root", default=str(Path(__file__).resolve().parent.parent))
    parser.add_argument("--report-dir", default=str(Path(__file__).resolve().parent / "reports"))
    parser.add_argument("--log-file", default="")
    args = parser.parse_args()

    repo_root = Path(args.repo_root).resolve()
    report_dir = Path(args.report_dir).resolve()
    log_file = Path(args.log_file).resolve() if args.log_file else None

    llm = LLMClient()
    requirements, test_methods = collect_project_context(repo_root)
    gap_analysis = analyze_requirements_and_gaps(llm, requirements, test_methods)

    print(f"[AI-AGENT] Provider: {gap_analysis.provider} ({gap_analysis.model})")
    print(f"[AI-AGENT] Scanned {len(test_methods)} existing JUnit/Selenium test methods.")
    print(f"[AI-AGENT] Executing dynamic scenarios against {args.base_url} ...")

    results = execute_dynamic_scenarios(args.base_url)
    failures = [r for r in results if not r.passed]
    root_cause = analyze_failure_logs(llm, failures, log_file)

    md_path, json_path = write_reports(report_dir, args.base_url, gap_analysis, results, root_cause)

    for r in results:
        tag = "PASS" if r.passed else "FAIL"
        print(f"  [{tag}] {r.id} - {r.name} ({r.duration_ms} ms): {r.details}")

    print(f"[AI-AGENT] Reports saved to:\n  - {md_path}\n  - {json_path}")

    if failures:
        print(f"[AI-AGENT] FAILED: {len(failures)} scenario(s) failed. Stopping CI/CD pipeline.")
        return 1

    print(f"[AI-AGENT] SUCCESS: All {len(results)} AI Agent scenarios passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
