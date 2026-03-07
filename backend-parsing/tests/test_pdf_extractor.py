"""pdf_extractor.py 단위 테스트."""
import pytest
from unittest.mock import patch, MagicMock
from app.services.pdf_extractor import extract_text, _extract_with_pdfplumber, OCR_FALLBACK_THRESHOLD


class TestExtractWithPdfplumber:
    def test_returns_empty_on_invalid_pdf(self):
        result = _extract_with_pdfplumber(b"not a valid pdf")
        assert result == ""


class TestExtractText:
    @pytest.mark.asyncio
    async def test_uses_pdfplumber_when_enough_text(self):
        long_text = "x" * (OCR_FALLBACK_THRESHOLD + 100)
        with patch("app.services.pdf_extractor._extract_with_pdfplumber", return_value=long_text):
            result = await extract_text(b"fake_pdf")
            assert result == long_text

    @pytest.mark.asyncio
    async def test_falls_back_to_ocr_when_short_text(self):
        short_text = "x" * 10
        ocr_text = "OCR extracted text " * 50
        with patch("app.services.pdf_extractor._extract_with_pdfplumber", return_value=short_text):
            with patch("app.services.ocr_service.extract_with_ocr", return_value=ocr_text) as mock_ocr:
                result = await extract_text(b"fake_pdf")
                mock_ocr.assert_called_once()
                assert result == ocr_text
