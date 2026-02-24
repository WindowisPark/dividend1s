"""registry_parser 단위 테스트.

실제 등기부 텍스트 패턴을 픽스처로 사용해 파싱 정확도를 검증한다.
"""
import pytest

from app.normalizer.rights_normalizer import normalize_right_type
from app.services.registry_parser import (
    _extract_amount,
    _extract_date,
    _extract_property_address,
    _extract_right_type_label,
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
