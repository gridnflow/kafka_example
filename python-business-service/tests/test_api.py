import pytest
import tempfile
import os
from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)


def write_tmp(content: str, suffix: str) -> str:
    f = tempfile.NamedTemporaryFile(mode="w", suffix=suffix, delete=False, encoding="utf-8")
    f.write(content)
    f.close()
    return f.name


class TestHealthEndpoint:

    def test_health_returns_ok(self):
        response = client.get("/health")
        assert response.status_code == 200
        assert response.json()["status"] == "ok"


class TestExtractEndpoint:

    def test_extract_english_file(self):
        path = write_tmp("This is an English document about Apache Kafka.", ".txt")
        response = client.post("/extract", json={
            "file_id": "file-001",
            "file_name": "english.txt",
            "file_type": "TXT",
            "file_location": path,
        })
        assert response.status_code == 200
        data = response.json()
        assert data["file_id"] == "file-001"
        assert data["language"] == "ENGLISH"
        assert data["title"] == "english"
        assert data["character_count"] > 0
        os.unlink(path)

    def test_extract_korean_file(self):
        path = write_tmp("이 문서는 한국어 테스트입니다. 카프카와 마이크로서비스를 다룹니다.", ".txt")
        response = client.post("/extract", json={
            "file_id": "file-002",
            "file_name": "korean.txt",
            "file_type": "TXT",
            "file_location": path,
        })
        assert response.status_code == 200
        assert response.json()["language"] == "KOREAN"
        os.unlink(path)

    def test_extract_missing_file_returns_fallback(self):
        response = client.post("/extract", json={
            "file_id": "file-003",
            "file_name": "missing.pdf",
            "file_type": "PDF",
            "file_location": "/nonexistent/path/missing.pdf",
        })
        assert response.status_code == 200
        data = response.json()
        assert data["title"] == "missing"
        assert data["language"] == "UNKNOWN"
        assert data["character_count"] == 0

    def test_extract_csv_file(self):
        path = write_tmp("id,name,value\n1,Alpha,100\n2,Beta,200\n", ".csv")
        response = client.post("/extract", json={
            "file_id": "file-004",
            "file_name": "data.csv",
            "file_type": "CSV",
            "file_location": path,
        })
        assert response.status_code == 200
        assert response.json()["title"] == "data"
        os.unlink(path)


class TestTranslateEndpoint:

    def test_translate_english_to_german_stub(self):
        response = client.post("/translate", json={
            "file_id": "file-001",
            "source_language": "ENGLISH",
            "target_language": "GERMAN",
            "title": "Annual Report",
            "description": "A financial document",
            "keywords": ["finance", "growth"],
        })
        assert response.status_code == 200
        data = response.json()
        assert data["file_id"] == "file-001"
        assert "[DE]" in data["translated_title"]
        assert data["source_language"] == "ENGLISH"
        assert data["target_language"] == "GERMAN"
        assert data["original_title"] == "Annual Report"

    def test_translate_korean_to_german(self):
        response = client.post("/translate", json={
            "file_id": "file-002",
            "source_language": "KOREAN",
            "target_language": "GERMAN",
            "title": "한국어 제목",
            "description": "한국어 설명",
            "keywords": ["카프카"],
        })
        assert response.status_code == 200
        data = response.json()
        assert "[DE]" in data["translated_title"]
        assert data["original_title"] == "한국어 제목"
        assert data["original_keywords"] == ["카프카"]

    def test_translate_same_language_no_change(self):
        response = client.post("/translate", json={
            "file_id": "file-003",
            "source_language": "GERMAN",
            "target_language": "GERMAN",
            "title": "Jahresbericht",
            "description": "Ein Bericht",
            "keywords": ["Finanzen"],
        })
        assert response.status_code == 200
        data = response.json()
        assert data["translated_title"] == "Jahresbericht"
        assert data["translated_keywords"] == ["Finanzen"]

    def test_translate_preserves_all_original_fields(self):
        response = client.post("/translate", json={
            "file_id": "file-004",
            "source_language": "FRENCH",
            "target_language": "GERMAN",
            "title": "Rapport Annuel",
            "description": "Un document financier",
            "keywords": ["finance", "croissance"],
        })
        assert response.status_code == 200
        data = response.json()
        assert data["original_title"] == "Rapport Annuel"
        assert data["original_description"] == "Un document financier"
        assert data["original_keywords"] == ["finance", "croissance"]
