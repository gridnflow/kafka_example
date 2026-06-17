import os
import logging
import httpx
from app.models.schemas import Language

logger = logging.getLogger(__name__)

DEEPL_API_KEY = os.getenv("DEEPL_API_KEY", "")
DEEPL_API_URL = "https://api-free.deepl.com/v2/translate"

LANGUAGE_TO_DEEPL: dict[Language, str] = {
    Language.ENGLISH:  "EN",
    Language.KOREAN:   "KO",
    Language.FRENCH:   "FR",
    Language.SPANISH:  "ES",
    Language.ITALIAN:  "IT",
    Language.CHINESE:  "ZH",
    Language.JAPANESE: "JA",
    Language.GERMAN:   "DE",
}


class TranslationService:

    def translate_metadata(
        self,
        title: str,
        description: str,
        keywords: list[str],
        source_language: Language,
        target_language: Language,
    ) -> tuple[str, str, list[str]]:
        """Returns (translated_title, translated_description, translated_keywords)."""

        if source_language == target_language:
            return title, description, keywords

        if not DEEPL_API_KEY:
            logger.warning("DEEPL_API_KEY not set — returning stub translations")
            return self._stub(title, description, keywords)

        try:
            translated_title = self._call_deepl(title, source_language, target_language)
            translated_description = self._call_deepl(description, source_language, target_language)
            translated_keywords = [
                self._call_deepl(kw, source_language, target_language) for kw in keywords
            ]
            return translated_title, translated_description, translated_keywords
        except Exception as e:
            logger.error(f"DeepL API error: {e} — falling back to stub")
            return self._stub(title, description, keywords)

    def _call_deepl(self, text: str, source: Language, target: Language) -> str:
        if not text or not text.strip():
            return text

        source_code = LANGUAGE_TO_DEEPL.get(source, "EN")
        target_code = LANGUAGE_TO_DEEPL.get(target, "DE")

        response = httpx.post(
            DEEPL_API_URL,
            headers={"Authorization": f"DeepL-Auth-Key {DEEPL_API_KEY}"},
            json={
                "text": [text],
                "source_lang": source_code,
                "target_lang": target_code,
            },
            timeout=10.0,
        )
        response.raise_for_status()
        data = response.json()
        return data["translations"][0]["text"]

    def _stub(self, title: str, description: str, keywords: list[str]) -> tuple[str, str, list[str]]:
        """Stub translation when API key is not configured."""
        return (
            f"[DE] {title}",
            f"[DE] {description}",
            [f"[DE] {kw}" for kw in keywords],
        )
