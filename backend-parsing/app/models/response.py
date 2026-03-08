"""Pydantic 응답 모델 — docs/05-api-contracts.md POST /parse/registry 스펙 기준."""
from datetime import date
from typing import Any, Literal, Optional

from pydantic import BaseModel


class RightItem(BaseModel):
    """개별 권리 관계 항목. docs/03-db-schema.md rights 테이블 구조와 동기화."""

    section_type: Literal["A", "B"]
    registration_number: Optional[str] = None
    receipt_date: Optional[date] = None
    registration_cause_date: Optional[date] = None
    registration_cause: Optional[str] = None
    right_type: str                          # normalizer 변환 후 표준 코드
    right_type_label: Optional[str] = None  # 등기부 원문 표현 (예: "근저당권설정")
    creditor_name: Optional[str] = None
    debtor_name: Optional[str] = None
    obligor_name: Optional[str] = None
    max_claim_amount: Optional[int] = None  # 원 단위 정수
    principal_amount: Optional[int] = None  # 원 단위 정수
    is_cancelled: bool = False
    cancel_date: Optional[date] = None
    cancel_cause: Optional[str] = None
    confidence_score: int = 0               # 0-100 파싱 신뢰도
    parsing_method: str = "regex"           # regex | llm_fallback | manual
    sort_order: int
    raw_data: dict[str, Any] = {}


class ParseRegistryData(BaseModel):
    parser_version: str
    property_address: Optional[str] = None
    property_details: dict[str, Any] = {}
    section_a_raw: list[Any] = []
    section_b_raw: list[Any] = []
    rights: list[RightItem]


class ErrorBody(BaseModel):
    code: str
    message: str
    detail: Optional[str] = None


class ParseRegistryResponse(BaseModel):
    success: bool
    data: Optional[ParseRegistryData] = None
    error: Optional[ErrorBody] = None
