# CLAUDE.md — 배당1초 (Dividend1s) AI 작업 규칙

> **경고: 이 파일을 읽은 즉시, 코드 작성 전에 아래 지정된 문서를 반드시 읽어야 합니다.**
> 문서를 읽지 않고 작성한 코드는 프로젝트 규칙을 위반한 것으로 간주합니다.

---

## MANDATORY: 작업 시작 전 필수 읽기 순서

**어떤 작업이든 시작 전에 아래 파일을 순서대로 읽으시오.**

```
1. docs/00-index.md          ← 전체 문서 맵 및 변경 이력
2. docs/01-prd.md            ← 제품 요구사항 (무엇을 만드는가)
3. docs/02-architecture.md   ← 시스템 아키텍처 (어떻게 구성되는가)
4. docs/03-db-schema.md      ← DB 스키마 + DDL (데이터 구조)
5. docs/04-tech-stack.md     ← 기술 스택 제약 (무엇으로 만드는가)
```

**작업 유형별 추가 읽기:**
- API 코드 작성 시    → `docs/05-api-contracts.md` 추가 필독
- 새 기능 개발 시     → `docs/06-coding-conventions.md` 추가 필독
- DB 변경 작업 시     → `docs/03-db-schema.md` 재확인 후 변경 내역 업데이트 필수

---

## 프로젝트 한 줄 요약

> 부동산 등기부등본 PDF를 업로드하면 NPL 배당금과 수익률을 1초 만에 계산해 리포트로 제공하는 B2B/B2H 웹 서비스.

---

## 절대 규칙 (Non-Negotiable Rules)

### 기술 스택 — 임의 변경 금지
| 영역 | 확정 스택 | 대체 불가 |
|------|-----------|-----------|
| Frontend | Next.js → Vercel | React 단독, Vite 등 금지 |
| Backend Core | Java 21 + Spring Boot 3.x | Kotlin, Node.js 등 금지 |
| Backend Parsing | Python 3.11+ + FastAPI | Flask, Django 등 금지 |
| Database | PostgreSQL (Supabase) | MySQL, MongoDB 등 금지 |
| 결제 | Toss Payments 또는 PortOne | 직접 카드사 연동 금지 |

### 코드 작성 규칙
1. **DB 스키마를 먼저 확인하고** 테이블/컬럼명을 그대로 사용한다.
2. **API 계약서를 먼저 확인하고** 엔드포인트 경로·파라미터를 그대로 구현한다.
3. 새로운 테이블·컬럼 추가 시 `docs/03-db-schema.md`를 **코드 작성 전에** 먼저 업데이트한다.
4. 새로운 API 엔드포인트 추가 시 `docs/05-api-contracts.md`를 **코드 작성 전에** 먼저 업데이트한다.
5. 환경변수는 `.env.example`에 반드시 키 이름을 추가한다 (값 제외).
6. 서비스 간 통신은 반드시 `docs/02-architecture.md`에 정의된 흐름을 따른다.

### 절대 하지 말 것
- `docs/` 폴더의 파일을 읽지 않고 코드부터 작성하는 행위
- 확정된 기술 스택을 임의로 교체하거나 추가하는 행위
- DB 마이그레이션 없이 스키마를 변경하는 행위
- 결제 관련 로직을 Core API 외부(Frontend 등)에 구현하는 행위
- `raw_response` JSONB 컬럼에 민감 정보(카드번호 등) 저장하는 행위

---

## SSOT 문서 업데이트 프로토콜

아키텍처·스키마·API 계약이 변경될 때 반드시 아래 순서를 따른다.

```
[1] 해당 docs/ 문서 업데이트
      ↓
[2] docs/00-index.md의 변경 이력(Changelog) 업데이트
      ↓
[3] 코드 작성 시작
```

문서 업데이트 없이 코드를 먼저 변경하는 것은 허용되지 않는다.

---

## 프로젝트 디렉토리 구조

```
Dividend1s/
├── CLAUDE.md                    ← 현재 파일 (AI 규칙 + 게이트키퍼)
├── docs/                        ← SSOT (Single Source of Truth)
│   ├── 00-index.md              ← 문서 맵 + 변경 이력
│   ├── 01-prd.md                ← 제품 요구사항
│   ├── 02-architecture.md       ← 시스템 아키텍처
│   ├── 03-db-schema.md          ← DB 스키마 + DDL
│   ├── 04-tech-stack.md         ← 기술 스택 제약 및 버전
│   ├── 05-api-contracts.md      ← 서비스 간 API 계약
│   └── 06-coding-conventions.md ← 코딩 규칙 (언어별)
├── frontend/                    ← Next.js (→ Vercel)
├── backend-core/                ← Java Spring Boot (→ Railway)
├── backend-parsing/             ← Python FastAPI (→ Railway)
├── database/
│   └── migrations/              ← SQL 마이그레이션 파일
└── .env.example                 ← 환경변수 키 목록 (값 없음)
```

---

## 현재 개발 단계

> **Phase 0 — 프로젝트 설계 완료, Phase 1 개발 시작 전**

- [x] PRD 확정
- [x] 시스템 아키텍처 확정
- [x] DB 스키마 초안 확정
- [ ] 기술 스택 버전 확정 (`docs/04-tech-stack.md`)
- [ ] API 계약 초안 작성 (`docs/05-api-contracts.md`)
- [ ] 모노레포 초기화 (각 서비스 boilerplate)
- [ ] DB 마이그레이션 v1 작성
