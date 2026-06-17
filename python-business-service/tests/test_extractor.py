import pytest
import tempfile
import os
from app.extractor.metadata_extractor import MetadataExtractor
from app.models.schemas import Language, FileType

extractor = MetadataExtractor()


def write_tmp(content: str, suffix: str) -> str:
    f = tempfile.NamedTemporaryFile(mode="w", suffix=suffix, delete=False, encoding="utf-8")
    f.write(content)
    f.close()
    return f.name


class TestLanguageDetection:

    def test_english_text(self):
        path = write_tmp("This is an English document about software engineering and Kafka.", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["language"] == Language.ENGLISH
        os.unlink(path)

    def test_korean_text(self):
        path = write_tmp("이 문서는 한국어로 작성된 카프카 테스트입니다. 마이크로서비스 아키텍처를 설명합니다.", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["language"] == Language.KOREAN
        os.unlink(path)

    def test_japanese_text(self):
        path = write_tmp("これは日本語のテストです。カフカとスプリングブートを使ってイベント駆動アーキテクチャを実装します。", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["language"] == Language.JAPANESE
        os.unlink(path)

    def test_chinese_text(self):
        path = write_tmp("这是一个中文测试文档。使用卡夫卡和Spring Boot实现事件驱动架构和微服务。", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["language"] == Language.CHINESE
        os.unlink(path)

    def test_french_text(self):
        path = write_tmp(
            "Ce document est rédigé en français. Il décrit l'architecture orientée événements "
            "avec Apache Kafka et Spring Boot pour le traitement de documents.", ".txt"
        )
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["language"] in (Language.FRENCH, Language.ENGLISH)
        os.unlink(path)


class TestMetadataExtraction:

    def test_title_from_filename_when_no_tika_title(self):
        path = write_tmp("Some content here.", ".txt")
        result = extractor.extract(path, "annual-report.txt", FileType.TXT)
        assert result["title"] == "annual-report"
        os.unlink(path)

    def test_description_from_content(self):
        path = write_tmp("Hello world. This is a test document about Kafka events.", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert "Kafka" in result["description"]
        os.unlink(path)

    def test_character_count(self):
        content = "A" * 200
        path = write_tmp(content, ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["character_count"] >= 200  # may include newline/metadata chars
        os.unlink(path)

    def test_page_count_defaults_to_one(self):
        path = write_tmp("Simple text file.", ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert result["page_count"] == 1
        os.unlink(path)

    def test_csv_file(self):
        path = write_tmp("id,name,value\n1,Product A,100\n2,Product B,200\n", ".csv")
        result = extractor.extract(path, "data.csv", FileType.CSV)
        assert result["title"] == "data"
        assert result["character_count"] > 0
        os.unlink(path)

    def test_file_not_found_returns_fallback(self):
        result = extractor.extract("/nonexistent/path/file.pdf", "report.pdf", FileType.PDF)
        assert result["title"] == "report"
        assert result["language"] == Language.UNKNOWN
        assert result["character_count"] == 0

    def test_description_truncated_at_500_chars(self):
        path = write_tmp("X " * 500, ".txt")
        result = extractor.extract(path, "doc.txt", FileType.TXT)
        assert len(result["description"]) <= 503  # 500 + "..."
        os.unlink(path)
