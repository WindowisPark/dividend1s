"""rights_normalizer.py 단위 테스트 — right_type 매핑 검증."""
import pytest
from app.normalizer.rights_normalizer import normalize_right_type, RIGHT_TYPE_MAP


class TestNormalizeRightType:
    """모든 right_type 매핑이 DB 스키마(docs/03-db-schema.md)와 일치하는지 검증."""

    VALID_RIGHT_TYPES = {
        "mortgage", "fixed_mortgage", "provisional_attachment",
        "attachment", "lease_right", "superficies",
        "ownership", "ownership_transfer", "other",
    }

    def test_all_mapped_values_are_valid(self):
        """RIGHT_TYPE_MAP의 모든 값이 DB 스키마에 정의된 right_type에 포함."""
        for label, code in RIGHT_TYPE_MAP.items():
            assert code in self.VALID_RIGHT_TYPES, (
                f"'{label}' → '{code}' is not a valid right_type"
            )

    def test_fallback_returns_other(self):
        """매핑되지 않는 원문은 'other' 반환."""
        assert normalize_right_type("알수없는권리") == "other"

    @pytest.mark.parametrize("label,expected", [
        ("근저당권설정", "mortgage"),
        ("근저당권이전", "mortgage"),
        ("근저당권말소", "mortgage"),
        ("저당권설정", "fixed_mortgage"),
        ("저당권말소", "fixed_mortgage"),
        ("저당권이전", "fixed_mortgage"),
        ("가압류", "provisional_attachment"),
        ("압류", "attachment"),
        ("전세권설정", "lease_right"),
        ("전세권말소", "lease_right"),
        ("전세권이전", "lease_right"),
        ("소유권이전", "ownership_transfer"),
        ("소유권보존", "ownership"),
        ("지상권설정", "superficies"),
        ("임차권등기명령", "lease_right"),
        ("주택임차권", "lease_right"),
        ("임차권설정", "lease_right"),
    ])
    def test_specific_mappings(self, label, expected):
        """개별 권리 유형 원문 → 표준 코드 매핑 검증."""
        assert normalize_right_type(label) == expected

    def test_partial_match(self):
        """원문에 권리 유형이 포함된 경우에도 매핑."""
        assert normalize_right_type("제1호 근저당권설정등기") == "mortgage"

    def test_empty_string(self):
        assert normalize_right_type("") == "other"
