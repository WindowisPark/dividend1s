"""PDF 텍스트 추출 — 1차: pdfplumber, 폴백: OCR."""
import io
import logging

logger = logging.getLogger(__name__)

# 이 값 미만(chars)이면 이미지 PDF로 판단하고 OCR 폴백 실행
OCR_FALLBACK_THRESHOLD = 500


async def extract_text(pdf_bytes: bytes) -> str:
    """PDF 바이트에서 텍스트 추출. 텍스트가 부족하면 OCR 폴백 실행."""
    text = _extract_with_pdfplumber(pdf_bytes)

    if len(text.strip()) < OCR_FALLBACK_THRESHOLD:
        logger.info(
            "추출 텍스트 %d자 — OCR 폴백 실행 (임계값: %d자)",
            len(text.strip()),
            OCR_FALLBACK_THRESHOLD,
        )
        from .ocr_service import extract_with_ocr

        text = await extract_with_ocr(pdf_bytes)

    return text


def _extract_with_pdfplumber(pdf_bytes: bytes) -> str:
    """pdfplumber를 사용해 PDF 텍스트 추출."""
    import pdfplumber

    text_parts: list[str] = []
    try:
        with pdfplumber.open(io.BytesIO(pdf_bytes)) as pdf:
            for page in pdf.pages:
                page_text = page.extract_text() or ""
                text_parts.append(page_text)
    except Exception as e:
        logger.warning("pdfplumber 추출 실패: %s", e)

    return "\n".join(text_parts)
