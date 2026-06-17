import pytest
from unittest.mock import patch, MagicMock
from app.translator.translation_service import TranslationService
from app.models.schemas import Language

translator = TranslationService()


class TestTranslationService:

    def test_stub_when_no_api_key(self):
        title, desc, kw = translator.translate_metadata(
            title="Annual Report",
            description="A financial report",
            keywords=["finance", "report"],
            source_language=Language.ENGLISH,
            target_language=Language.GERMAN,
        )
        assert title == "[DE] Annual Report"
        assert desc == "[DE] A financial report"
        assert kw == ["[DE] finance", "[DE] report"]

    def test_no_translation_when_same_language(self):
        title, desc, kw = translator.translate_metadata(
            title="Jahresbericht",
            description="Ein Bericht",
            keywords=["Finanzen"],
            source_language=Language.GERMAN,
            target_language=Language.GERMAN,
        )
        # Must return originals unchanged
        assert title == "Jahresbericht"
        assert desc == "Ein Bericht"
        assert kw == ["Finanzen"]

    def test_stub_korean_to_german(self):
        title, desc, kw = translator.translate_metadata(
            title="한국어 제목",
            description="한국어 설명입니다",
            keywords=["카프카", "마이크로서비스"],
            source_language=Language.KOREAN,
            target_language=Language.GERMAN,
        )
        assert "[DE]" in title
        assert "[DE]" in desc
        assert all("[DE]" in k for k in kw)

    def test_stub_empty_keywords(self):
        title, desc, kw = translator.translate_metadata(
            title="Title",
            description="Desc",
            keywords=[],
            source_language=Language.ENGLISH,
            target_language=Language.GERMAN,
        )
        assert kw == []

    def test_deepl_api_called_when_key_set(self):
        mock_response = MagicMock()
        mock_response.json.return_value = {"translations": [{"text": "Jahresbericht"}]}
        mock_response.raise_for_status = MagicMock()

        with patch("app.translator.translation_service.DEEPL_API_KEY", "test-key"), \
             patch("app.translator.translation_service.httpx.post", return_value=mock_response) as mock_post:

            title, _, _ = translator.translate_metadata(
                title="Annual Report",
                description="A report",
                keywords=[],
                source_language=Language.ENGLISH,
                target_language=Language.GERMAN,
            )

            assert mock_post.called
            assert title == "Jahresbericht"

    def test_deepl_api_failure_falls_back_to_stub(self):
        with patch("app.translator.translation_service.DEEPL_API_KEY", "test-key"), \
             patch("app.translator.translation_service.httpx.post", side_effect=Exception("Connection error")):

            title, desc, kw = translator.translate_metadata(
                title="Report",
                description="Desc",
                keywords=["key"],
                source_language=Language.ENGLISH,
                target_language=Language.GERMAN,
            )
            # Falls back to stub on error
            assert "[DE]" in title
