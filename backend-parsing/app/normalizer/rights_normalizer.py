"""등기 원문 텍스트를 표준 right_type 코드로 매핑.

docs/03-db-schema.md rights.right_type 컬럼 값과 동기화.
새로운 권리 유형 추가 시 해당 문서도 함께 업데이트하세요.
"""

RIGHT_TYPE_MAP: dict[str, str] = {
    # 근저당권
    "근저당권설정": "mortgage",
    "근저당권이전": "mortgage",
    "근저당권말소": "mortgage",
    # 저당권
    "저당권설정": "fixed_mortgage",
    "저당권말소": "fixed_mortgage",
    "저당권이전": "fixed_mortgage",
    # 가압류
    "가압류": "provisional_attachment",
    # 압류
    "압류": "attachment",
    # 가처분
    "가처분": "other",
    # 전세권
    "전세권설정": "lease_right",
    "전세권말소": "lease_right",
    "전세권이전": "lease_right",
    # 소유권 (갑구)
    "소유권이전": "ownership_transfer",
    "소유권보존": "ownership",
    "소유권이전청구권가등기": "ownership_transfer",
    # 지상권
    "지상권설정": "superficies",
    "지상권말소": "superficies",
    # 지역권
    "지역권설정": "other",
    # 임차권
    "임차권등기명령": "lease_right",
    "주택임차권": "lease_right",
    "임차권설정": "lease_right",
}


def normalize_right_type(right_type_label: str) -> str:
    """원문 라벨에서 표준 right_type 코드를 반환. 매핑 없으면 'other'."""
    for label, code in RIGHT_TYPE_MAP.items():
        if label in right_type_label:
            return code
    return "other"
