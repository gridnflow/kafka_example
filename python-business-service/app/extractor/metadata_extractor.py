import os
import logging
from pathlib import Path
from app.models.schemas import Language, FileType, LANGDETECT_CODE_MAP

logger = logging.getLogger(__name__)

# Unicode block ranges for script-based language detection
# (same logic as removed Java MetadataExtractor)
SCRIPT_RANGES: dict[Language, tuple[int, int]] = {
    Language.KOREAN:   (0xAC00, 0xD7A3),   # Hangul syllables
    Language.JAPANESE: (0x3040, 0x30FF),    # Hiragana + Katakana
    Language.CHINESE:  (0x4E00, 0x9FFF),    # CJK Unified Ideographs
}

try:
    import tika
    tika.initVM()
    from tika import parser as tika_parser
    TIKA_AVAILABLE = True
    logger.info("Apache Tika initialized")
except Exception as e:
    TIKA_AVAILABLE = False
    logger.warning(f"Tika not available, using fallback extraction: {e}")

try:
    from langdetect import detect, LangDetectException
    LANGDETECT_AVAILABLE = True
except ImportError:
    LANGDETECT_AVAILABLE = False


class MetadataExtractor:

    def extract(self, file_location: str, file_name: str, file_type: FileType) -> dict:
        if not os.path.exists(file_location):
            logger.warning(f"File not found, using filename fallback: {file_location}")
            return self._fallback(file_name, file_type)

        try:
            return self._extract_with_tika(file_location, file_name, file_type)
        except Exception as e:
            logger.error(f"Extraction failed for {file_location}: {e}")
            return self._fallback(file_name, file_type)

    def _extract_with_tika(self, file_location: str, file_name: str, file_type: FileType) -> dict:
        if not TIKA_AVAILABLE:
            return self._extract_plaintext(file_location, file_name, file_type)

        parsed = tika_parser.from_file(file_location)
        content: str = parsed.get("content") or ""
        metadata: dict = parsed.get("metadata") or {}

        title = (
            metadata.get("dc:title")
            or metadata.get("title")
            or self._stem(file_name)
        )
        description = (
            metadata.get("dc:description")
            or metadata.get("subject")
            or self._truncate(content, 500)
        )
        raw_keywords = metadata.get("Keywords") or metadata.get("meta:keyword") or ""
        keywords = [k.strip() for k in raw_keywords.split(",") if k.strip()][:10]
        page_count = int(metadata.get("xmpTPg:NPages") or metadata.get("meta:page-count") or 1)
        language = self._detect_language(content)

        return {
            "title": title.strip(),
            "description": description.strip(),
            "keywords": keywords,
            "language": language,
            "character_count": len(content),
            "page_count": page_count,
        }

    def _extract_plaintext(self, file_location: str, file_name: str, file_type: FileType) -> dict:
        """Fallback for when Tika server is unavailable — reads file as plain text."""
        try:
            content = Path(file_location).read_text(errors="ignore")
        except Exception:
            return self._fallback(file_name, file_type)

        language = self._detect_language(content)
        return {
            "title": self._stem(file_name),
            "description": self._truncate(content, 500),
            "keywords": [],
            "language": language,
            "character_count": len(content),
            "page_count": 1,
        }

    def _detect_language(self, content: str) -> Language:
        if not content or len(content) < 10:
            return Language.UNKNOWN

        sample = content[:3000]

        # Script-based detection first (most reliable for CJK)
        for lang, (lo, hi) in SCRIPT_RANGES.items():
            count = sum(1 for c in sample if lo <= ord(c) <= hi)
            if count / len(sample) > 0.03:
                return lang

        # langdetect for Latin-based languages
        if LANGDETECT_AVAILABLE:
            try:
                code = detect(sample)
                return LANGDETECT_CODE_MAP.get(code, Language.ENGLISH)
            except Exception:
                pass

        return Language.ENGLISH

    def _stem(self, file_name: str) -> str:
        return Path(file_name).stem

    def _truncate(self, text: str, limit: int) -> str:
        text = " ".join(text.split())
        return text[:limit] + "..." if len(text) > limit else text

    def _fallback(self, file_name: str, file_type: FileType) -> dict:
        return {
            "title": self._stem(file_name),
            "description": f"{file_type.value} document",
            "keywords": [],
            "language": Language.UNKNOWN,
            "character_count": 0,
            "page_count": 1,
        }
