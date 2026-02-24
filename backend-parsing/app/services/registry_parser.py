"""등기부등본 텍스트 → 구조화된 데이터 변환.

파싱 파이프라인 (docs/06-coding-conventions.md):
  1. pdfplumber 텍스트 추출 (pdf_extractor.py)
  2. 갑구/을구 섹션 분리
  3. 행 단위 파싱 → RightItem 변환
  4. right_type 정규화 (normalizer/rights_normalizer.py)
  5. is_cancelled 판단 (말소 문자열 + 말소원인)
"""
import logging
import re
from dataclasses import dataclass, field
from datetime import date
from typing import Optional

from ..models.response import RightItem
from ..normalizer.rights_normalizer import normalize_right_type

logger = logging.getLogger(__name__)


@dataclass
class ParsedRegistry:
    property_address: Optional[str] = None
    property_details: dict = field(default_factory=dict)
    section_a_raw: list = field(default_factory=list)
    section_b_raw: list = field(default_factory=list)
    rights: list[RightItem] = field(default_factory=list)


def parse_registry(text: str) -> ParsedRegistry:
    """등기부 전문 텍스트를 파싱해 ParsedRegistry 반환."""
    result = ParsedRegistry()
    result.property_address = _extract_property_address(text)
    result.property_details = _extract_property_details(text)

    section_a_text, section_b_text = _split_sections(text)
    result.section_a_raw = _extract_raw_rows(section_a_text)
    result.section_b_raw = _extract_raw_rows(section_b_text)

    rights: list[RightItem] = []
    sort_order = 1

    for row in result.section_a_raw:
        right = _row_to_right_item(row, "A", sort_order)
        if right:
            rights.append(right)
            sort_order += 1

    for row in result.section_b_raw:
        right = _row_to_right_item(row, "B", sort_order)
        if right:
            rights.append(right)
            sort_order += 1

    result.rights = rights
    logger.info(
        "파싱 완료: 권리 %d건 (갑구 %d, 을구 %d)",
        len(rights),
        sum(1 for r in rights if r.section_type == "A"),
        sum(1 for r in rights if r.section_type == "B"),
    )
    return result


# ─────────────────────────────────────────────────────────────
# 내부 유틸 함수
# ─────────────────────────────────────────────────────────────

def _extract_property_address(text: str) -> Optional[str]:
    """부동산 소재지 추출."""
    patterns = [
        r"소\s*재\s*지\s*번\s*[:\s]+(.+?)(?:\n|$)",
        r"(?:건물|토지)\s*소재지\s*[:\s]+(.+?)(?:\n|$)",
        r"[【\[]\s*부동산의\s*표시\s*[】\]]\s*\n(.+?)(?:\n|$)",
    ]
    for pattern in patterns:
        m = re.search(pattern, text, re.MULTILINE)
        if m:
            return m.group(1).strip()
    return None


def _extract_property_details(text: str) -> dict:
    """건물 면적·구조·용도 추출."""
    details: dict = {}

    area_m = re.search(r"(?:전용면적|면\s*적)\s*[:\s]+([0-9.]+)\s*㎡", text)
    if area_m:
        details["면적_m2"] = float(area_m.group(1))

    structure_m = re.search(r"구\s*조\s*[:\s]+(.+?)(?:\n|$)", text)
    if structure_m:
        details["구조"] = structure_m.group(1).strip()

    usage_m = re.search(r"용\s*도\s*[:\s]+(.+?)(?:\n|$)", text)
    if usage_m:
        details["용도"] = usage_m.group(1).strip()

    return details


def _split_sections(text: str) -> tuple[str, str]:
    """갑구/을구 섹션 분리."""
    section_a_pat = re.compile(r"[【\[（(]\s*갑\s*구\s*[】\]）)]", re.IGNORECASE)
    section_b_pat = re.compile(r"[【\[（(]\s*을\s*구\s*[】\]）)]", re.IGNORECASE)

    a_match = section_a_pat.search(text)
    b_match = section_b_pat.search(text)

    if a_match and b_match:
        return text[a_match.start():b_match.start()], text[b_match.start():]
    if a_match:
        return text[a_match.start():], ""
    if b_match:
        return "", text[b_match.start():]
    return "", ""


def _extract_raw_rows(section_text: str) -> list[dict]:
    """섹션 텍스트에서 순위번호 기준으로 행 목록 추출."""
    rows: list[dict] = []
    pattern = re.compile(
        r"^(\d+(?:-\d+)?)\s+(.+?)(?=\n\d+(?:-\d+)?\s|\Z)",
        re.MULTILINE | re.DOTALL,
    )
    for m in pattern.finditer(section_text):
        rows.append(
            {
                "registration_number": m.group(1).strip(),
                "raw_text": m.group(0).strip(),
            }
        )
    return rows


def _row_to_right_item(
    row: dict, section_type: str, sort_order: int
) -> Optional[RightItem]:
    """원시 행 dict를 RightItem으로 변환. 권리목적 판별 실패 시 None 반환."""
    raw_text = row.get("raw_text", "")

    right_type_label = _extract_right_type_label(raw_text)
    if not right_type_label:
        return None

    right_type = normalize_right_type(right_type_label)
    is_cancelled = "말소" in raw_text
    cancel_cause = _extract_cancel_cause(raw_text) if is_cancelled else None

    return RightItem(
        section_type=section_type,  # type: ignore[arg-type]
        registration_number=row.get("registration_number"),
        receipt_date=_extract_date(raw_text, "접수"),
        registration_cause_date=_extract_date(raw_text, "설정"),
        right_type=right_type,
        right_type_label=right_type_label,
        creditor_name=_extract_name(raw_text, ["채권자", "근저당권자", "저당권자", "전세권자"]),
        debtor_name=_extract_name(raw_text, ["채무자", "근저당설정자"]),
        obligor_name=_extract_name(raw_text, ["채무자겸소유자", "채무자겸설정자"]),
        max_claim_amount=_extract_amount(raw_text, ["채권최고액", "전세금"]),
        is_cancelled=is_cancelled,
        cancel_cause=cancel_cause,
        sort_order=sort_order,
        raw_data={"text": raw_text},
    )


_RIGHT_TYPE_LABELS = [
    "근저당권설정", "근저당권이전", "근저당권말소",
    "저당권설정", "저당권말소", "저당권이전",
    "가압류", "압류", "가처분",
    "전세권설정", "전세권말소", "전세권이전",
    "소유권이전", "소유권보존", "소유권이전청구권가등기",
    "지상권설정", "지역권설정",
    "임차권등기명령", "주택임차권", "임차권설정",
]


def _extract_right_type_label(text: str) -> Optional[str]:
    for label in _RIGHT_TYPE_LABELS:
        if label in text:
            return label
    return None


def _extract_cancel_cause(text: str) -> Optional[str]:
    m = re.search(r"말소원인\s*[:\s]+(.+?)(?:\n|$)", text)
    return m.group(1).strip() if m else "말소"


def _extract_date(text: str, keyword: str) -> Optional[date]:
    pattern = rf"{keyword}[일자]?\s*[:\s]+(\d{{4}})[-./년\s](\d{{1,2}})[-./월\s](\d{{1,2}})"
    m = re.search(pattern, text)
    if m:
        try:
            return date(int(m.group(1)), int(m.group(2)), int(m.group(3)))
        except ValueError:
            return None
    return None


def _extract_name(text: str, keywords: list[str]) -> Optional[str]:
    for kw in keywords:
        m = re.search(rf"{kw}\s*[:\s]+([^\s\n,]+)", text)
        if m:
            return m.group(1).strip()
    return None


def _extract_amount(text: str, keywords: list[str]) -> Optional[int]:
    for kw in keywords:
        m = re.search(rf"{kw}\s*[:\s]*금?\s*([0-9,]+)\s*원", text)
        if m:
            try:
                return int(m.group(1).replace(",", ""))
            except ValueError:
                return None
    return None
