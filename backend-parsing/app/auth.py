from fastapi import Header, HTTPException, status
from .config import settings


async def verify_internal_token(
    x_internal_token: str = Header(..., alias="X-Internal-Token"),
) -> None:
    """Core API → Parsing Service 내부 인증 토큰 검증."""
    if x_internal_token != settings.service_token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid internal service token",
        )
