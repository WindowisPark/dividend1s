import logging

from fastapi import FastAPI

from .config import settings
from .routers import parse

logging.basicConfig(
    level=settings.log_level.upper(),
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)

app = FastAPI(
    title="Dividend1s Parsing Service",
    description="배당1초 — 등기부등본 PDF 파싱 마이크로서비스",
    version="0.1.0",
    docs_url="/docs",
    redoc_url="/redoc",
)

app.include_router(parse.router)


@app.get("/health", tags=["health"])
async def health() -> dict:
    return {"status": "ok", "service": "parsing"}
