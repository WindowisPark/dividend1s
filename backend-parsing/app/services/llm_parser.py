"""Tier 1-A: LLM Fallback Parser.

regex 매칭에 실패한 등기 행에 대해 LLM을 호출하여
권리유형, 금액, 채권자 등을 구조화 추출한다.

비용: fallback 행에만 호출 — 건당 약 50-100원.
실패 시 해당 행은 무시 (배당 계산에 영향 없음).
"""
import json
import logging
from datetime import date
from typing import Optional

from ..config import settings
from ..models.response import RightItem
from ..normalizer.rights_normalizer import normalize_right_type

logger = logging.getLogger(__name__)

_EXTRACTION_PROMPT = """\
당신은 한국 부동산 등기부등본 파싱 전문가입니다.
아래 등기부등본의 원시 텍스트에서 다음 필드를 JSON으로 추출하세요.

필드:
- right_type_label: 권리목적 (예: "근저당권설정", "가압류", "소유권이전" 등)
- creditor_name: 채권자/권리자 이름 (없으면 null)
- debtor_name: 채무자 이름 (없으면 null)
- max_claim_amount: 채권최고액 또는 전세금 (원 단위 정수, 없으면 null)
- principal_amount: 청구금액 (원 단위 정수, 없으면 null)
- receipt_date: 접수일 (YYYY-MM-DD, 없으면 null)
- registration_cause_date: 설정일/등기원인일 (YYYY-MM-DD, 없으면 null)
- is_cancelled: 말소 여부 (true/false)

중요: 반드시 유효한 JSON만 출력하세요. 설명 없이 JSON만 응답합니다.

텍스트:
{text}
"""


def try_llm_fallback(
    unparsed_rows: list[dict], start_sort_order: int
) -> list[RightItem]:
    """LLM을 사용해 regex 실패 행을 파싱.

    LLM 미설정이거나 호출 실패 시 빈 리스트 반환 (안전한 격리).
    """
    if not settings.llm_fallback_enabled or not settings.llm_api_key:
        logger.debug("LLM fallback 비활성화 — %d건 스킵", len(unparsed_rows))
        return []

    results: list[RightItem] = []
    sort_order = start_sort_order

    for row in unparsed_rows:
        try:
            right = _parse_single_row_with_llm(row, sort_order)
            if right:
                results.append(right)
                sort_order += 1
        except Exception:
            logger.warning(
                "LLM fallback 실패: reg_num=%s",
                row.get("registration_number"),
                exc_info=True,
            )

    if results:
        logger.info("LLM fallback 파싱 성공: %d/%d건", len(results), len(unparsed_rows))

    return results


def _parse_single_row_with_llm(row: dict, sort_order: int) -> Optional[RightItem]:
    """단일 행에 대해 LLM 호출 → RightItem 변환."""
    raw_text = row.get("raw_text", "")
    section_type = row.get("section_type", "B")

    prompt = _EXTRACTION_PROMPT.format(text=raw_text)
    response_text = _call_llm(prompt)
    if not response_text:
        return None

    parsed = _parse_llm_response(response_text)
    if not parsed or not parsed.get("right_type_label"):
        return None

    right_type_label = parsed["right_type_label"]
    right_type = normalize_right_type(right_type_label)

    return RightItem(
        section_type=section_type,  # type: ignore[arg-type]
        registration_number=row.get("registration_number"),
        receipt_date=_safe_parse_date(parsed.get("receipt_date")),
        registration_cause_date=_safe_parse_date(parsed.get("registration_cause_date")),
        right_type=right_type,
        right_type_label=right_type_label,
        creditor_name=parsed.get("creditor_name"),
        debtor_name=parsed.get("debtor_name"),
        max_claim_amount=_safe_int(parsed.get("max_claim_amount")),
        principal_amount=_safe_int(parsed.get("principal_amount")),
        is_cancelled=bool(parsed.get("is_cancelled", False)),
        confidence_score=60,          # LLM fallback 기본 신뢰도
        parsing_method="llm_fallback",
        sort_order=sort_order,
        raw_data={"text": raw_text, "llm_response": parsed},
    )


def _call_llm(prompt: str) -> Optional[str]:
    """LLM API 호출. provider에 따라 Anthropic 또는 OpenAI 호출."""
    try:
        if settings.llm_provider == "anthropic":
            return _call_anthropic(prompt)
        elif settings.llm_provider == "openai":
            return _call_openai(prompt)
        else:
            logger.error("알 수 없는 LLM provider: %s", settings.llm_provider)
            return None
    except Exception:
        logger.warning("LLM API 호출 실패", exc_info=True)
        return None


def _call_anthropic(prompt: str) -> Optional[str]:
    """Anthropic Claude API 호출 (동기)."""
    import httpx

    response = httpx.post(
        "https://api.anthropic.com/v1/messages",
        headers={
            "x-api-key": settings.llm_api_key,
            "anthropic-version": "2023-06-01",
            "content-type": "application/json",
        },
        json={
            "model": settings.llm_model,
            "max_tokens": 512,
            "messages": [{"role": "user", "content": prompt}],
        },
        timeout=30.0,
    )
    response.raise_for_status()
    data = response.json()
    content = data.get("content", [])
    if content and content[0].get("type") == "text":
        return content[0]["text"]
    return None


def _call_openai(prompt: str) -> Optional[str]:
    """OpenAI API 호출 (동기)."""
    import httpx

    response = httpx.post(
        "https://api.openai.com/v1/chat/completions",
        headers={
            "Authorization": f"Bearer {settings.llm_api_key}",
            "Content-Type": "application/json",
        },
        json={
            "model": settings.llm_model,
            "max_tokens": 512,
            "messages": [{"role": "user", "content": prompt}],
        },
        timeout=30.0,
    )
    response.raise_for_status()
    data = response.json()
    choices = data.get("choices", [])
    if choices:
        return choices[0].get("message", {}).get("content")
    return None


def _parse_llm_response(text: str) -> Optional[dict]:
    """LLM 응답 텍스트에서 JSON 추출."""
    text = text.strip()
    # JSON 블록 내에서 추출 (```json ... ``` 패턴 지원)
    if "```" in text:
        import re
        m = re.search(r"```(?:json)?\s*\n?(.*?)\n?```", text, re.DOTALL)
        if m:
            text = m.group(1).strip()

    try:
        return json.loads(text)
    except json.JSONDecodeError:
        logger.debug("LLM 응답 JSON 파싱 실패: %s", text[:200])
        return None


def _safe_parse_date(value: Optional[str]) -> Optional[date]:
    if not value:
        return None
    try:
        return date.fromisoformat(value)
    except (ValueError, TypeError):
        return None


def _safe_int(value) -> Optional[int]:
    if value is None:
        return None
    try:
        return int(value)
    except (ValueError, TypeError):
        return None
