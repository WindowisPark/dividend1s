# 배당1초 (Dividend1s)

> 부동산 등기부등본 PDF를 업로드하면 NPL 배당금과 수익률을 **1초 만에** 계산해 리포트로 제공하는 B2B/B2H 웹 서비스

전문가가 수동으로 엑셀에 입력하며 수행하던 **30분의 권리 분석을 1초로 단축**하고, 휴먼 에러를 제거합니다.

---

## 핵심 플로우

```
PDF 업로드 + 예상 낙찰가 입력
  → 등기부등본 파싱 (갑구/을구 권리 추출)
  → Rule Engine 배당 계산 (법정 순위 기반)
  → Paywall 결제
  → 리포트 열람 + PDF 다운로드
```

## 아키텍처

```
┌─────────────────┐     HTTPS/SSE     ┌──────────────────────┐    HTTP     ┌──────────────────┐
│  Next.js 14     │ ◄──────────────► │  Spring Boot 3.2     │ ─────────► │  FastAPI          │
│  (Vercel)       │                   │  Core API (Railway)  │            │  Parsing (Railway)│
│                 │                   │  - Rule Engine       │            │  - pdfplumber     │
│  - Upload UI    │                   │  - Payment           │            │  - OCR Fallback   │
│  - Paywall      │                   │  - Report Generator  │            │  - NLP/Regex      │
│  - Dashboard    │                   │                      │            │                    │
└─────────────────┘                   └──────────┬───────────┘            └──────────────────┘
                                                 │
                                      ┌──────────▼───────────┐
                                      │  Supabase            │
                                      │  - PostgreSQL 15     │
                                      │  - Object Storage    │
                                      ├──────────────────────┤
                                      │  Upstash Redis       │
                                      │  - 상태 캐싱 / 중복방지│
                                      └──────────────────────┘
```

## 기술 스택

| 영역 | 스택 |
|------|------|
| Frontend | Next.js 14 (App Router), Tailwind CSS, shadcn/ui, Zustand, TanStack Query |
| Backend Core | Java 21, Spring Boot 3.2, Spring Data JPA, Spring Security (JWT) |
| Backend Parsing | Python 3.11+, FastAPI, pdfplumber, pytesseract |
| Database | PostgreSQL 15 (Supabase), Upstash Redis |
| Payment | Toss Payments |
| Infra | Vercel, Railway, GitHub Actions, Flyway |

## 프로젝트 구조

```
Dividend1s/
├── frontend/           # Next.js (Vercel)
├── backend-core/       # Java Spring Boot (Railway)
├── backend-parsing/    # Python FastAPI (Railway)
├── database/
│   └── migrations/     # Flyway SQL 마이그레이션
├── docs/               # SSOT 설계 문서
│   ├── 00-index.md     # 문서 맵 + 변경 이력
│   ├── 01-prd.md       # 제품 요구사항
│   ├── 02-architecture.md
│   ├── 03-db-schema.md
│   ├── 04-tech-stack.md
│   ├── 05-api-contracts.md
│   └── 06-coding-conventions.md
└── .env.example        # 환경변수 키 목록
```

## 로컬 개발 환경

### 사전 요구사항

- Java 21+
- Python 3.11+
- Node.js 18+
- PostgreSQL 15+ (또는 Supabase 프로젝트)

### 실행

```bash
# 1. 환경변수 설정
cp .env.example .env
# .env 파일에 실제 값 입력

# 2. Frontend
cd frontend
npm install
npm run dev              # http://localhost:3000

# 3. Backend Core
cd backend-core
./gradlew bootRun        # http://localhost:8080

# 4. Backend Parsing
cd backend-parsing
poetry install
uvicorn app.main:app --reload --port 8000  # http://localhost:8000
```

## 배당 순위 규칙

```
1순위: 경매집행비용
2순위: 당해세 (해당 부동산에 부과된 국세/지방세)
3순위: 최우선변제금 (소액임차인, 최우선 임금채권)
4순위: 설정일자순 담보물권 (근저당, 전세권, 가압류 등)
5순위: 일반 채권 (안분 배당)
```

## 테스트

```bash
# Backend Core
cd backend-core && ./gradlew test

# Backend Parsing
cd backend-parsing && python -m pytest tests/

# Frontend
cd frontend && npm test
```

## 문서

프로젝트의 모든 설계 결정은 `docs/` 폴더에 SSOT(Single Source of Truth)로 관리됩니다.
코드 작성 전에 반드시 관련 문서를 먼저 확인하세요.

## 라이선스

Private - All rights reserved.
