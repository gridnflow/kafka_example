from pydantic import BaseModel
from typing import Optional
from enum import Enum


class FileType(str, Enum):
    PDF = "PDF"
    DOCX = "DOCX"
    TXT = "TXT"
    CSV = "CSV"
    IMAGE = "IMAGE"
    UNKNOWN = "UNKNOWN"


class Language(str, Enum):
    ENGLISH = "ENGLISH"
    KOREAN = "KOREAN"
    FRENCH = "FRENCH"
    SPANISH = "SPANISH"
    ITALIAN = "ITALIAN"
    CHINESE = "CHINESE"
    JAPANESE = "JAPANESE"
    GERMAN = "GERMAN"
    UNKNOWN = "UNKNOWN"


LANGDETECT_CODE_MAP = {
    "en": Language.ENGLISH,
    "ko": Language.KOREAN,
    "fr": Language.FRENCH,
    "es": Language.SPANISH,
    "it": Language.ITALIAN,
    "zh-cn": Language.CHINESE,
    "zh-tw": Language.CHINESE,
    "ja": Language.JAPANESE,
    "de": Language.GERMAN,
}


# ── Request / Response schemas ────────────────────────────────────────────────

class ExtractRequest(BaseModel):
    file_id: str
    file_name: str
    file_type: FileType
    file_location: str


class ExtractResponse(BaseModel):
    file_id: str
    title: str
    description: str
    keywords: list[str]
    language: Language
    character_count: int
    page_count: int


class TranslateRequest(BaseModel):
    file_id: str
    source_language: Language
    target_language: Language
    title: str
    description: str
    keywords: list[str]


class TranslateResponse(BaseModel):
    file_id: str
    source_language: Language
    target_language: Language
    translated_title: str
    translated_description: str
    translated_keywords: list[str]
    original_title: str
    original_description: str
    original_keywords: list[str]
