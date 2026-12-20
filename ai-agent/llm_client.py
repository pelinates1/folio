"""
Multi-provider LLM client for the FOLIO AI Test Agent.

Supported providers (checked in order):
1. Google Gemini API (free tier) via GEMINI_API_KEY
2. Groq API (free tier) via GROQ_API_KEY
3. Local Ollama via OLLAMA_HOST (default http://localhost:11434)
4. Deterministic static-analysis fallback when no LLM backend is reachable
"""

from __future__ import annotations

import json
import os
import urllib.error
import urllib.request
from dataclasses import dataclass
from typing import Optional


@dataclass
class LLMResult:
    provider: str
    model: str
    content: str
    live_llm: bool


class LLMClient:
    def __init__(self, timeout_seconds: int = 25) -> None:
        self.timeout_seconds = timeout_seconds

    def complete(self, system_prompt: str, user_prompt: str, fallback_text: str) -> LLMResult:
        gemini_key = os.getenv("GEMINI_API_KEY", "").strip()
        if gemini_key:
            res = self._call_gemini(gemini_key, system_prompt, user_prompt)
            if res is not None:
                return res

        groq_key = os.getenv("GROQ_API_KEY", "").strip()
        if groq_key:
            res = self._call_groq(groq_key, system_prompt, user_prompt)
            if res is not None:
                return res

        if os.getenv("FOLIO_AI_SKIP_OLLAMA", "").lower() != "true":
            res = self._call_ollama(system_prompt, user_prompt)
            if res is not None:
                return res

        return LLMResult(
            provider="Deterministic-Rule-Engine (Fallback)",
            model="static-analyzer-v1",
            content=fallback_text,
            live_llm=False,
        )

    def _call_gemini(self, api_key: str, system_prompt: str, user_prompt: str) -> Optional[LLMResult]:
        custom_model = os.getenv("GEMINI_MODEL", "").strip()
        models = [custom_model] if custom_model else [
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
        ]
        payload = {
            "system_instruction": {"parts": [{"text": system_prompt}]},
            "contents": [{"parts": [{"text": user_prompt}]}],
            "generationConfig": {"temperature": 0.2, "maxOutputTokens": 900},
        }
        for model in models:
            url = (
                f"https://generativelanguage.googleapis.com/v1beta/models/"
                f"{model}:generateContent?key={api_key}"
            )
            try:
                data = self._post_json(url, payload, headers={"Content-Type": "application/json"})
                text = data["candidates"][0]["content"]["parts"][0]["text"].strip()
                return LLMResult(provider="Google Gemini API", model=model, content=text, live_llm=True)
            except urllib.error.HTTPError as err:
                body = err.read().decode("utf-8", errors="replace")[:200]
                print(f"[AI-Agent] Gemini model '{model}' HTTP {err.code}: {body}", flush=True)
            except Exception as err:
                print(f"[AI-Agent] Gemini model '{model}' error: {type(err).__name__}", flush=True)
        return None

    def _call_groq(self, api_key: str, system_prompt: str, user_prompt: str) -> Optional[LLMResult]:
        model = os.getenv("GROQ_MODEL", "llama-3.3-70b-versatile")
        url = "https://api.groq.com/openai/v1/chat/completions"
        payload = {
            "model": model,
            "temperature": 0.2,
            "max_tokens": 900,
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {api_key}",
        }
        try:
            data = self._post_json(url, payload, headers=headers)
            text = data["choices"][0]["message"]["content"].strip()
            return LLMResult(provider="Groq API", model=model, content=text, live_llm=True)
        except Exception:
            return None

    def _call_ollama(self, system_prompt: str, user_prompt: str) -> Optional[LLMResult]:
        host = os.getenv("OLLAMA_HOST", "http://localhost:11434").rstrip("/")
        model = os.getenv("OLLAMA_MODEL", "").strip()
        try:
            if not model:
                req = urllib.request.Request(f"{host}/api/tags", method="GET")
                with urllib.request.urlopen(req, timeout=3) as resp:
                    tags = json.loads(resp.read().decode("utf-8"))
                    models = tags.get("models", [])
                    if not models:
                        return None
                    model = models[0]["name"]

            payload = {
                "model": model,
                "stream": False,
                "messages": [
                    {"role": "system", "content": system_prompt},
                    {"role": "user", "content": user_prompt},
                ],
            }
            data = self._post_json(
                f"{host}/api/chat",
                payload,
                headers={"Content-Type": "application/json"},
            )
            text = data["message"]["content"].strip()
            return LLMResult(provider="Local Ollama", model=model, content=text, live_llm=True)
        except Exception:
            return None

    def _post_json(self, url: str, payload: dict, headers: dict) -> dict:
        body = json.dumps(payload).encode("utf-8")
        req = urllib.request.Request(url, data=body, headers=headers, method="POST")
        with urllib.request.urlopen(req, timeout=self.timeout_seconds) as resp:
            return json.loads(resp.read().decode("utf-8"))
