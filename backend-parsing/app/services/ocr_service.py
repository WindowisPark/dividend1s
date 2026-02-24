"""OCR 폴백 서비스 — Tesseract(로컬) → Google Vision(클라우드) 순서."""
import io
import logging
from typing import Optional

logger = logging.getLogger(__name__)


async def extract_with_ocr(pdf_bytes: bytes) -> str:
    """이미지 PDF OCR. Tesseract 우선 시도, 실패 시 Google Vision으로 폴백."""
    text = _try_tesseract(pdf_bytes)
    if text:
        return text

    logger.warning("Tesseract OCR 실패 또는 빈 결과 — Google Vision 시도")
    text = await _try_google_vision(pdf_bytes)
    return text or ""


def _try_tesseract(pdf_bytes: bytes) -> Optional[str]:
    """pdf2image로 PDF → 이미지 변환 후 pytesseract로 한국어 OCR 수행."""
    try:
        import pytesseract
        from pdf2image import convert_from_bytes

        images = convert_from_bytes(pdf_bytes, dpi=200)
        texts: list[str] = []
        for img in images:
            page_text = pytesseract.image_to_string(img, lang="kor+eng")
            texts.append(page_text)

        result = "\n".join(texts).strip()
        if not result:
            return None

        logger.info("Tesseract OCR 완료: %d자 추출", len(result))
        return result

    except Exception as e:
        logger.warning("Tesseract OCR 실패: %s", e)
        return None


async def _try_google_vision(pdf_bytes: bytes) -> Optional[str]:
    """Google Vision API OCR (비용 발생 — GOOGLE_VISION_CREDENTIALS 설정 시에만 활성화)."""
    from app.config import settings

    if not settings.google_vision_credentials:
        logger.info("Google Vision 자격증명 미설정 — 스킵")
        return None

    try:
        # TODO: Google Vision API 구현
        # from google.cloud import vision
        # client = vision.ImageAnnotatorClient()
        # ...
        logger.info("Google Vision OCR: 미구현 (TODO)")
        return None
    except Exception as e:
        logger.warning("Google Vision OCR 실패: %s", e)
        return None
