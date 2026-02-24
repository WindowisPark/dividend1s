# 02-architecture.md — 시스템 아키텍처

> **상태: ✅ 확정**
> 서비스 간 통신 방식·책임 범위를 변경하기 전에 이 문서를 먼저 업데이트하세요.

---

## 전체 아키텍처 다이어그램

```
════════════════════════════════════════════════════════════
[LAYER 1] CLIENT
════════════════════════════════════════════════════════════

  ┌──────────────────────────────────────────────────────┐
  │            Next.js  (Vercel CDN + Edge)              │
  │                                                      │
  │  /upload         → PDF + 낙찰가 입력 폼              │
  │  /analysis/[id]  → 분석 진행 상태 (Polling/SSE)      │
  │  /payment/[id]   → 결제 Paywall (Toss/PortOne 위젯)  │
  │  /report/[id]    → 결과 대시보드 + PDF 다운로드       │
  └────────────────────────────┬─────────────────────────┘
                               │ HTTPS REST
                               │ SSE (분석 상태 실시간 push)

════════════════════════════════════════════════════════════
[LAYER 2] APPLICATION
════════════════════════════════════════════════════════════

  ┌────────────────────────────▼─────────────────────────────────────┐
  │              Java / Spring Boot  Core API                        │
  │                    (Railway)                                     │
  │                                                                  │
  │  ┌─────────────┐  ┌──────────────────┐  ┌────────────────────┐  │
  │  │ Auth Module  │  │  Analysis        │  │  Payment Module    │  │
  │  │ (JWT/OAuth2) │  │  Orchestrator    │  │  (Toss / PortOne)  │  │
  │  └─────────────┘  │  · Job 생성       │  │  · Paywall 제어    │  │
  │                   │  · 상태 관리       │  │  · Webhook 수신    │  │
  │  ┌─────────────┐  │  · Parsing 서비스  │  │  · 트랜잭션 처리   │  │
  │  │ Rule Engine  │  │    HTTP 호출      │  └────────────────────┘  │
  │  │ (배당 계산)  │◄─│  · 결과 조합      │                          │
  │  └─────────────┘  └──────────────────┘  ┌────────────────────┐  │
  │                                          │  Report Generator  │  │
  │                                          │  · PDF 렌더링       │  │
  │                                          │  · 차트 생성        │  │
  │                                          └────────────────────┘  │
  └──────────────────────────────────┬───────────────────────────────┘
                                     │ HTTP (Internal REST)
                  ┌──────────────────▼───────────────────────────────┐
                  │      Python / FastAPI  Parsing Service           │
                  │              (Railway — 별도 마이크로서비스)       │
                  │                                                  │
                  │  ┌───────────────┐   ┌────────────────────────┐ │
                  │  │ PDF Extractor  │   │  NLP / Regex Parser    │ │
                  │  │ (pdfplumber)  │──▶│  (권리 관계 구조화)     │ │
                  │  └───────────────┘   └───────────┬────────────┘ │
                  │  ┌───────────────┐               │              │
                  │  │ OCR Fallback  │               ▼              │
                  │  │ (Tesseract /  │   ┌────────────────────────┐ │
                  │  │ Google Vision)│   │  JSON Normalizer        │ │
                  │  └───────────────┘   │  (표준 스키마 변환)     │ │
                  │                      └────────────────────────┘ │
                  └──────────────────────────────────────────────────┘

════════════════════════════════════════════════════════════
[LAYER 3] DATA
════════════════════════════════════════════════════════════

  ┌─────────────────────────────────────────────────────────────────┐
  │  Supabase (PostgreSQL + Object Storage)                          │
  │  ┌─────────────────────────────┐  ┌────────────────────────┐   │
  │  │  PostgreSQL                 │  │  Storage               │   │
  │  │  · users                    │  │  · documents/  (PDF)   │   │
  │  │  · analysis_requests        │  │  · reports/    (PDF)   │   │
  │  │  · documents                │  └────────────────────────┘   │
  │  │  · parsed_registries        │                                │
  │  │  · rights            (JSONB)│                                │
  │  │  · dividend_calculations    │                                │
  │  │  · dividend_distribution_   │                                │
  │  │    items                    │                                │
  │  │  · payments                 │                                │
  │  │  · reports                  │                                │
  │  │  · audit_logs               │                                │
  │  └─────────────────────────────┘                                │
  └─────────────────────────────────────────────────────────────────┘

  ┌──────────────────────────────────┐
  │  Upstash Redis (Serverless)      │
  │  · 분석 Job 상태 캐싱 (SSE용)     │
  │  · 중복 제출 방지 (Idempotency)   │
  └──────────────────────────────────┘

════════════════════════════════════════════════════════════
[LAYER 4] EXTERNAL SERVICES
════════════════════════════════════════════════════════════

  ┌──────────────────┐   ┌──────────────────┐   ┌──────────────────┐
  │  Toss Payments   │   │    PortOne        │   │ Google Vision API│
  │  (결제 위젯)     │   │  (결제 대안)      │   │ (이미지 PDF OCR) │
  └──────────────────┘   └──────────────────┘   └──────────────────┘
```

---

## 핵심 데이터 흐름 (Happy Path)

```
① 사용자  → PDF 업로드 + 예상 낙찰가 입력
② Core API → analysis_request 생성 (status: pending)
           → Supabase Storage에 PDF 저장
           → document 레코드 생성
③ Core API → Parsing Service HTTP 호출 (동기 방식, 타임아웃 60s)
④ Parsing  → PDF OCR 및 NLP 파싱 수행
           → rights[] JSON 반환
⑤ Core API → parsed_registries + rights 레코드 저장
           → analysis_request.status = 'calculating'
           → Rule Engine 실행
⑥ Rule Engine → 배당 순위 결정 → 채권자별 배당금 계산
              → dividend_calculations + dividend_distribution_items 저장
              → Report PDF 생성 → Supabase Storage 저장
              → analysis_request.status = 'completed'
⑦ 사용자  → 결과 미리보기 화면 도달 → Paywall 트리거
⑧ 결제    → Toss/PortOne 결제 위젯 → 결제 완료
          → Webhook 수신 → payments.status = 'completed'
          → reports.is_accessible = true
⑨ 사용자  → 최종 리포트 열람 + PDF 다운로드
```

---

## 서비스 책임 분리 (Bounded Context)

| 서비스 | 책임 | 금지 사항 |
|--------|------|-----------|
| **Frontend (Next.js)** | UI 렌더링, 파일 업로드, 결제 위젯 호출, 결과 표시 | 배당 계산 로직, 결제 검증 |
| **Core API (Spring Boot)** | 비즈니스 오케스트레이션, Rule Engine, 결제 트랜잭션 관리, 보고서 생성 | PDF 파싱/OCR |
| **Parsing Service (FastAPI)** | PDF 텍스트 추출, OCR, 권리 관계 정규화, JSON 반환 | DB 직접 접근, 결제 로직 |
| **PostgreSQL (Supabase)** | 모든 정형 데이터 영속화 | — |
| **Storage (Supabase)** | PDF 원본, 생성된 리포트 파일 저장 | — |
| **Redis (Upstash)** | 분석 상태 캐싱, 중복 요청 방지 | 영속 데이터 저장 |

---

## 서비스 간 통신 규약

| 통신 | 방식 | 비고 |
|------|------|------|
| Frontend ↔ Core API | REST (HTTPS) | JWT Bearer 인증 |
| Frontend ← Core API | SSE (Server-Sent Events) | 분석 상태 실시간 업데이트 |
| Core API → Parsing Service | REST (HTTP, internal) | 서비스 내부망, 별도 인증 토큰 |
| 결제사 → Core API | Webhook (HTTPS POST) | 결제사 IP 화이트리스트 검증 |
| Core API ↔ DB | JDBC (PostgreSQL) | Supabase connection string |
| Core API ↔ Redis | Lettuce (Spring) | Upstash TLS 연결 |

---

## 환경별 배포 구성

| 환경 | Frontend | Core API | Parsing Service | DB |
|------|----------|----------|-----------------|-----|
| **dev** | localhost:3000 | localhost:8080 | localhost:8000 | Supabase dev project |
| **staging** | Vercel preview | Railway staging | Railway staging | Supabase staging |
| **prod** | Vercel prod | Railway prod | Railway prod | Supabase prod |

---

## 인프라 비용 최적화 전략

- **Parsing Service:** Railway의 Sleep 기능 활용 (트래픽 없을 때 인스턴스 슬립)
- **Redis:** Upstash 서버리스 요금제 (요청 기반 과금, 월 최소 비용)
- **PDF Storage:** Supabase Storage (5GB 무료 티어 내 운영 목표)
- **Report PDF:** 생성 후 30일 후 자동 만료 처리 (Storage 절약)
