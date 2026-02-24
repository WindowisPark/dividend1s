"""POST /parse/registry — 등기부등본 PDF 파싱 엔드포인트.

docs/05-api-contracts.md Parsing Service 섹션 스펙을 따른다.
"""
import logging

from fastapi import APIRouter, Depends, Form, HTTPException, UploadFile, status

from ..auth import verify_internal_token
from ..models.response import ErrorBody, ParseRegistryData, ParseRegistryResponse
from ..services.pdf_extractor import extract_text
from ..services.registry_parser import parse_registry

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/parse", tags=["parse"])

PARSER_VERSION = "1.0.0"
ALLOWED_CONTENT_TYPES = {"application/pdf"}
MAX_FILE_BYTES = 20 * 1024 * 1024  # 20MB


@router.post(
    "/registry",
    response_model=ParseRegistryResponse,
    summary="등기부등본 PDF 파싱",
    description="PDF를 받아 갑구/을구 권리 관계를 JSON으로 반환합니다.",
)
async def parse_registry_endpoint(
    file: UploadFile,
    analysis_id: str = Form(...),
    _: None = Depends(verify_internal_token),
) -> ParseRegistryResponse:
    logger.info("파싱 요청: analysis_id=%s, filename=%s", analysis_id, file.filename)

    _validate_file(file)

    pdf_bytes = await file.read()
    if len(pdf_bytes) > MAX_FILE_BYTES:
        raise HTTPException(
            status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
            detail="파일 크기가 20MB를 초과합니다.",
        )

    text = await extract_text(pdf_bytes)

    if not text.strip():
        return ParseRegistryResponse(
            success=False,
            error=ErrorBody(
                code="PARSING_FAILED",
                message="PDF에서 텍스트를 추출할 수 없습니다.",
                detail="pdfplumber 및 OCR 폴백 모두 실패",
            ),
        )

    parsed = parse_registry(text)

    if not parsed.rights:
        logger.warning("analysis_id=%s: 권리 항목 0건 — 갑구/을구 섹션 미발견 가능성", analysis_id)

    return ParseRegistryResponse(
        success=True,
        data=ParseRegistryData(
            parser_version=PARSER_VERSION,
            property_address=parsed.property_address,
            property_details=parsed.property_details,
            section_a_raw=parsed.section_a_raw,
            section_b_raw=parsed.section_b_raw,
            rights=parsed.rights,
        ),
    )


def _validate_file(file: UploadFile) -> None:
    content_type = file.content_type or ""
    if content_type not in ALLOWED_CONTENT_TYPES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"PDF 파일만 허용됩니다. (받은 Content-Type: {content_type})",
        )
