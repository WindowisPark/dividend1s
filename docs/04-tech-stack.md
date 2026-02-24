# 04-tech-stack.md — 기술 스택 제약 및 버전

> **상태: ✅ 확정**
> 이 문서에 명시된 스택은 임의 변경 불가합니다.
> 새로운 라이브러리 추가 시 이 문서에 먼저 기록하고 이유를 명시하세요.

---

## 확정 기술 스택

### Frontend
| 항목 | 선택 | 버전 | 이유 |
|------|------|------|------|
| Framework | **Next.js** | 14.x (App Router) | SSR/SSG 지원, Vercel 네이티브 최적화 |
| 배포 | **Vercel** | — | Next.js 공식 플랫폼, 자동 CDN·Preview 배포 |
| Styling | **Tailwind CSS** | 3.x | 빠른 프로토타이핑, 클래스 기반 유지보수 |
| UI Components | **shadcn/ui** | latest | Tailwind 기반, Radix 접근성, 커스터마이징 용이 |
| 상태 관리 | **Zustand** | 4.x | 경량, Boilerplate 최소, Server State는 TanStack Query |
| 서버 상태 | **TanStack Query** | 5.x | 캐싱·리패치·분석 상태 polling 처리 |
| HTTP Client | **Axios** | 1.x | 인터셉터 기반 인증 토큰 자동 삽입 |
| 차트 | **Recharts** | 2.x | React 친화적, 배당 분포 시각화 |
| PDF 다운로드 | **react-pdf** | latest | 브라우저 PDF 렌더링 |
| 결제 위젯 | **Toss Payments SDK** | latest | PRD 확정 결제 수단 |

### Backend Core
| 항목 | 선택 | 버전 | 이유 |
|------|------|------|------|
| Language | **Java** | 21 (LTS) | Virtual Threads, Pattern Matching |
| Framework | **Spring Boot** | 3.2.x | 생태계, 보안, 트랜잭션 관리 |
| ORM | **Spring Data JPA** | (Spring Boot 내장) | 표준 CRUD, JPQL |
| DB Driver | **PostgreSQL JDBC** | 42.x | Supabase 연결 |
| Redis | **Spring Data Redis (Lettuce)** | (Spring Boot 내장) | Upstash TLS 연결 |
| 인증 | **Spring Security + JWT** | — | stateless JWT, OAuth2 대비 가능 |
| API 문서 | **SpringDoc (OpenAPI 3)** | 2.x | /swagger-ui 자동 생성 |
| PDF 생성 | **iText 7 (Community)** | 7.x | 서버사이드 PDF 리포트 렌더링 |
| 빌드 | **Gradle** | 8.x | Kotlin DSL, 캐시 빌드 |
| 테스트 | **JUnit 5 + Mockito** | — | 표준 단위/통합 테스트 |

### Backend Parsing (마이크로서비스)
| 항목 | 선택 | 버전 | 이유 |
|------|------|------|------|
| Language | **Python** | 3.11+ | AsyncIO, 타입 힌트, ML 생태계 |
| Framework | **FastAPI** | 0.110.x | async, 자동 OpenAPI, 고성능 |
| ASGI Server | **Uvicorn** | 0.29.x | FastAPI 공식 서버 |
| PDF 파싱 | **pdfplumber** | 0.10.x | 텍스트 기반 PDF 추출 (1차) |
| OCR (폴백) | **pytesseract** | 0.3.x | 이미지 PDF 로컬 OCR |
| OCR (폴백2) | **Google Vision API** | (google-cloud-vision) | 고정밀 OCR (비용 발생 주의) |
| 텍스트 처리 | **regex** + **re** | 표준 라이브러리 | 권리 관계 패턴 추출 |
| HTTP 클라이언트 | **httpx** | 0.26.x | async HTTP 지원 |
| 유효성 검사 | **Pydantic v2** | 2.x | FastAPI 기본, 스키마 강제 |
| 의존성 관리 | **Poetry** | 1.7.x | Lock 파일, 가상환경 통합 |
| 테스트 | **pytest + pytest-asyncio** | — | async 테스트 지원 |

### Database & Infrastructure
| 항목 | 선택 | 버전/플랜 | 이유 |
|------|------|-----------|------|
| Database | **PostgreSQL** | 15.x (via Supabase) | JSONB, 복잡한 권리관계 쿼리 |
| DB 호스팅 | **Supabase** | Free → Pro | PaaS, 자동 백업, Storage 통합 |
| File Storage | **Supabase Storage** | (Supabase 포함) | PDF 원본 + 리포트 저장 |
| Cache/Queue | **Upstash Redis** | Serverless | 요청 기반 과금, TLS 지원 |
| Core API 배포 | **Railway** | Hobby → Pro | Docker 기반, 자동 배포 |
| Parsing 배포 | **Railway** | (위와 동일) | 별도 서비스로 독립 배포 |
| CI/CD | **GitHub Actions** | — | 테스트 → 빌드 → 배포 자동화 |
| 마이그레이션 | **Flyway** | 9.x | Java 기반, Spring Boot 통합 |

---

## 환경변수 목록 (`.env.example` 기준)

```bash
# ── Frontend (Next.js) ──────────────────────────────────────
NEXT_PUBLIC_API_URL=               # Core API 기본 URL
NEXT_PUBLIC_TOSS_CLIENT_KEY=       # Toss Payments 클라이언트 키

# ── Core API (Spring Boot) ──────────────────────────────────
SPRING_DATASOURCE_URL=             # Supabase PostgreSQL JDBC URL
SPRING_DATASOURCE_USERNAME=
SPRING_DATASOURCE_PASSWORD=
SPRING_REDIS_URL=                  # Upstash Redis TLS URL
JWT_SECRET=                        # JWT 서명 비밀키 (최소 32자)
JWT_EXPIRATION_MS=

PARSING_SERVICE_URL=               # Parsing Service 내부 URL
PARSING_SERVICE_TOKEN=             # 내부 서비스 인증 토큰

TOSS_SECRET_KEY=                   # Toss Payments 시크릿 키
TOSS_WEBHOOK_SECRET=               # Toss Webhook 검증 시크릿

SUPABASE_URL=                      # Supabase 프로젝트 URL
SUPABASE_SERVICE_ROLE_KEY=         # 서버사이드 전용 (절대 노출 금지)

# ── Parsing Service (FastAPI) ────────────────────────────────
DATABASE_URL=                      # Supabase PostgreSQL URL (직접 접근 없음)
SERVICE_TOKEN=                     # Core API로부터의 인증 토큰
GOOGLE_VISION_CREDENTIALS=         # Google Vision API 자격증명 JSON 경로
```

---

## 버전 업그레이드 정책

| 구분 | 정책 |
|------|------|
| Patch 버전 | 자유롭게 업그레이드 (보안 패치 즉시 적용) |
| Minor 버전 | 테스트 통과 후 업그레이드, 이 문서에 기록 |
| Major 버전 | 팀 합의 + 마이그레이션 계획 수립 후 진행, 이 문서 업데이트 필수 |
| LTS 버전 | Java 21 LTS 고정 (다음 LTS인 Java 25 출시 전까지) |
