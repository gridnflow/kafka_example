import logging
from fastapi import FastAPI, HTTPException
from app.models.schemas import ExtractRequest, ExtractResponse, TranslateRequest, TranslateResponse
from app.extractor.metadata_extractor import MetadataExtractor
from app.translator.translation_service import TranslationService

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s - %(message)s",
)
logger = logging.getLogger(__name__)

app = FastAPI(title="Doc Processing — Business Logic Service", version="1.0.0")

extractor = MetadataExtractor()
translator = TranslationService()


@app.get("/health")
def health():
    return {"status": "ok", "service": "python-business-service"}


@app.post("/extract", response_model=ExtractResponse)
def extract_metadata(request: ExtractRequest) -> ExtractResponse:
    """
    Called by Java metadata-extraction-service.
    Extracts metadata and detects language from the file.
    """
    logger.info(f"Extracting: file_id={request.file_id} file_name={request.file_name}")
    try:
        result = extractor.extract(
            file_location=request.file_location,
            file_name=request.file_name,
            file_type=request.file_type,
        )
        return ExtractResponse(file_id=request.file_id, **result)
    except Exception as e:
        logger.error(f"Extraction failed: file_id={request.file_id} error={e}")
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/translate", response_model=TranslateResponse)
def translate_metadata(request: TranslateRequest) -> TranslateResponse:
    """
    Called by Java translation-service.
    Translates metadata fields into German.
    """
    logger.info(f"Translating: file_id={request.file_id} {request.source_language} → {request.target_language}")
    try:
        translated_title, translated_desc, translated_kw = translator.translate_metadata(
            title=request.title,
            description=request.description,
            keywords=request.keywords,
            source_language=request.source_language,
            target_language=request.target_language,
        )
        return TranslateResponse(
            file_id=request.file_id,
            source_language=request.source_language,
            target_language=request.target_language,
            translated_title=translated_title,
            translated_description=translated_desc,
            translated_keywords=translated_kw,
            original_title=request.title,
            original_description=request.description,
            original_keywords=request.keywords,
        )
    except Exception as e:
        logger.error(f"Translation failed: file_id={request.file_id} error={e}")
        raise HTTPException(status_code=500, detail=str(e))
