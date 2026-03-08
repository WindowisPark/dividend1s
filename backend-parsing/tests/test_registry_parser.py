"""registry_parser 단위 테스트.

실제 등기부 텍스트 패턴을 픽스처로 사용해 파싱 정확도를 검증한다.
"""
import pytest

from app.normalizer.rights_normalizer import normalize_right_type
from app.services.registry_parser import (
    _calculate_confidence,
    _extract_amount,
    _extract_date,
    _extract_property_address,
    _extract_right_type_label,
    _parse_korean_amount,
    _split_sections,
    parse_registry,
)


# ─────────────────────────────────────────────────────────────
# 섹션 분리
# ─────────────────────────────────────────────────────────────
class TestSplitSections:
    def test_splits_galgu_and_eulgu(self):
        text = (
            "부동산 표시\n"
            "【갑구】 (소유권에 관한 사항)\n"
            "1  소유권보존  2020년1월1일  홍길동\n"
            "【을구】 (소유권 이외의 권리에 관한 사항)\n"
            "1  근저당권설정  2021년3월15일  국민은행\n"
        )
        section_a, section_b = _split_sections(text)
        assert "갑구" in section_a
        assert "소유권보존" in section_a
        assert "을구" in section_b
        assert "근저당권설정" in section_b

    def test_only_galgu(self):
        text = "【갑구】\n1 소유권보존\n"
        section_a, section_b = _split_sections(text)
        assert "갑구" in section_a
        assert section_b == ""

    def test_no_sections(self):
        section_a, section_b = _split_sections("아무 텍스트")
        assert section_a == ""
        assert section_b == ""


# ─────────────────────────────────────────────────────────────
# 소재지 추출
# ─────────────────────────────────────────────────────────────
class TestExtractPropertyAddress:
    def test_extracts_sojaejibeon(self):
        text = "소재지번 서울특별시 서초구 반포동 1-1 래미안퍼스티지\n기타 정보"
        addr = _extract_property_address(text)
        assert addr is not None
        assert "서초구" in addr

    def test_returns_none_when_not_found(self):
        assert _extract_property_address("관련없는 텍스트") is None


# ─────────────────────────────────────────────────────────────
# 금액 추출
# ─────────────────────────────────────────────────────────────
class TestExtractAmount:
    def test_extracts_max_claim_amount(self):
        text = "채권최고액 금360,000,000원"
        assert _extract_amount(text, ["채권최고액"]) == 360_000_000

    def test_extracts_jeonse_amount(self):
        text = "전세금 금200,000,000원"
        assert _extract_amount(text, ["전세금"]) == 200_000_000

    def test_returns_none_when_not_found(self):
        assert _extract_amount("관련없는 텍스트", ["채권최고액"]) is None

    # Tier 1-B: 한글 금액 파싱
    def test_extracts_korean_amount_sam_eok(self):
        text = "채권최고액 금 삼억원"
        assert _extract_amount(text, ["채권최고액"]) == 300_000_000

    def test_extracts_korean_amount_complex(self):
        text = "채권최고액 금 일억오천만원"
        assert _extract_amount(text, ["채권최고액"]) == 150_000_000

    def test_extracts_korean_jeonse(self):
        text = "전세금 금 이억원"
        assert _extract_amount(text, ["전세금"]) == 200_000_000


# ─────────────────────────────────────────────────────────────
# Tier 1-B: 한글 금액 변환 단위 테스트
# ─────────────────────────────────────────────────────────────
class TestParseKoreanAmount:
    def test_sam_eok(self):
        assert _parse_korean_amount("삼억") == 300_000_000

    def test_il_eok_ocheon_man(self):
        assert _parse_korean_amount("일억오천만") == 150_000_000

    def test_sambeak_yukship_man(self):
        assert _parse_korean_amount("삼백육십만") == 3_600_000

    def test_cheon_man(self):
        assert _parse_korean_amount("천만") == 10_000_000

    def test_single_digit_eok(self):
        assert _parse_korean_amount("오억") == 500_000_000

    def test_mixed_large_units(self):
        assert _parse_korean_amount("이억삼천만") == 230_000_000

    def test_ship(self):
        assert _parse_korean_amount("십") == 10

    def test_empty_returns_none(self):
        assert _parse_korean_amount("") is None

    def test_spaces_ignored(self):
        assert _parse_korean_amount("삼 억") == 300_000_000


# ─────────────────────────────────────────────────────────────
# 날짜 추출
# ─────────────────────────────────────────────────────────────
class TestExtractDate:
    def test_extracts_receipt_date(self):
        from datetime import date

        text = "접수일 2021년 03월 15일"
        result = _extract_date(text, "접수")
        assert result == date(2021, 3, 15)

    def test_returns_none_when_not_found(self):
        assert _extract_date("관련없는 텍스트", "접수") is None


# ─────────────────────────────────────────────────────────────
# 권리목적 라벨 추출
# ─────────────────────────────────────────────────────────────
class TestExtractRightTypeLabel:
    def test_mortgage(self):
        assert _extract_right_type_label("근저당권설정 국민은행 채권최고액 금360,000,000원") == "근저당권설정"

    def test_provisional_attachment(self):
        assert _extract_right_type_label("가압류 채권자 ABC금융") == "가압류"

    def test_returns_none_for_unknown(self):
        assert _extract_right_type_label("알수없는권리유형") is None


# ─────────────────────────────────────────────────────────────
# right_type 정규화
# ─────────────────────────────────────────────────────────────
class TestNormalizeRightType:
    def test_mortgage(self):
        assert normalize_right_type("근저당권설정") == "mortgage"

    def test_provisional_attachment(self):
        assert normalize_right_type("가압류") == "provisional_attachment"

    def test_ownership_transfer(self):
        assert normalize_right_type("소유권이전") == "ownership_transfer"

    def test_unknown(self):
        assert normalize_right_type("알수없는권리") == "unknown"


# ─────────────────────────────────────────────────────────────
# 통합: parse_registry
# ─────────────────────────────────────────────────────────────
class TestParseRegistry:
    SAMPLE_TEXT = (
        "소재지번 서울특별시 서초구 반포동 1-1\n"
        "【갑구】 (소유권에 관한 사항)\n"
        "1 소유권보존 접수일 2019년 06월 10일\n"
        "【을구】 (소유권 이외의 권리에 관한 사항)\n"
        "1 근저당권설정 접수일 2019년 07월 01일 "
        "채권자 국민은행 채무자 홍길동 채권최고액 금360,000,000원\n"
        "2 가압류 접수일 2023년 02월 28일 채권자 서울세무서\n"
    )

    def test_property_address_extracted(self):
        result = parse_registry(self.SAMPLE_TEXT)
        assert result.property_address is not None
        assert "서초구" in result.property_address

    def test_rights_count(self):
        result = parse_registry(self.SAMPLE_TEXT)
        assert len(result.rights) >= 2

    def test_section_a_right_type(self):
        result = parse_registry(self.SAMPLE_TEXT)
        section_a_rights = [r for r in result.rights if r.section_type == "A"]
        assert any(r.right_type == "ownership_preservation" for r in section_a_rights)

    def test_section_b_mortgage(self):
        result = parse_registry(self.SAMPLE_TEXT)
        mortgages = [r for r in result.rights if r.right_type == "mortgage"]
        assert len(mortgages) >= 1
        assert mortgages[0].max_claim_amount == 360_000_000

    def test_sort_order_sequential(self):
        result = parse_registry(self.SAMPLE_TEXT)
        orders = [r.sort_order for r in result.rights]
        assert orders == sorted(orders)
        assert len(set(orders)) == len(orders)  # 중복 없음

    # Tier 1-C: 신뢰도 점수 + 파싱 방식
    def test_confidence_score_assigned(self):
        result = parse_registry(self.SAMPLE_TEXT)
        for right in result.rights:
            assert 0 <= right.confidence_score <= 100

    def test_parsing_method_is_regex(self):
        result = parse_registry(self.SAMPLE_TEXT)
        for right in result.rights:
            assert right.parsing_method == "regex"

    def test_mortgage_has_high_confidence(self):
        """근저당 — 권리유형+채권자+접수일+금액 모두 있으므로 높은 점수."""
        result = parse_registry(self.SAMPLE_TEXT)
        mortgages = [r for r in result.rights if r.right_type == "mortgage"]
        assert len(mortgages) >= 1
        assert mortgages[0].confidence_score >= 80


# ─────────────────────────────────────────────────────────────
# Tier 1-C: 신뢰도 점수 산정 단위 테스트
# ─────────────────────────────────────────────────────────────
class TestCalculateConfidence:
    def test_full_mortgage_score(self):
        from datetime import date as d
        score = _calculate_confidence(
            right_type_label="근저당권설정",
            creditor_name="국민은행",
            receipt_date=d(2021, 1, 1),
            amount=360_000_000,
            right_type="mortgage",
        )
        assert score == 100

    def test_mortgage_missing_amount(self):
        from datetime import date as d
        score = _calculate_confidence(
            right_type_label="근저당권설정",
            creditor_name="국민은행",
            receipt_date=d(2021, 1, 1),
            amount=None,
            right_type="mortgage",
        )
        assert score == 80  # 30 + 20 + 20 + 0 + 10

    def test_attachment_no_amount_needed(self):
        from datetime import date as d
        score = _calculate_confidence(
            right_type_label="가압류",
            creditor_name="서울세무서",
            receipt_date=d(2023, 1, 1),
            amount=None,
            right_type="provisional_attachment",
        )
        assert score == 100  # 30 + 20 + 20 + 20(불필요) + 10

    def test_minimal_info(self):
        score = _calculate_confidence(
            right_type_label="가처분",
            creditor_name=None,
            receipt_date=None,
            amount=None,
            right_type="other",
        )
        assert score == 50  # 30 + 0 + 0 + 20(불필요) + 0
