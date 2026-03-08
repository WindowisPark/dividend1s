# 03-db-schema.md — DB 스키마 (PostgreSQL)

> **상태: ✅ 초안 확정**
> DB 변경 시 반드시 이 문서를 먼저 수정하고, `database/migrations/` 에 새 마이그레이션 파일을 추가하세요.
> 절대로 코드에서 스키마를 먼저 변경하지 마세요.

---

## 테이블 관계도 (ERD 요약)

```
users
  └─< analysis_requests
        ├── documents
        │     └── parsed_registries
        │           └─< rights
        ├── dividend_calculations
        │     └─< dividend_distribution_items (→ rights)
        ├── payments
        └── reports (→ payments)

audit_logs → (users 참조, 독립적)
```

---

## 테이블 목록 및 목적

| 테이블 | 목적 |
|--------|------|
| `users` | 회원 정보 |
| `analysis_requests` | 분석 요청 (핵심 집계 엔티티, 상태 머신) |
| `documents` | 등기부등본 원본 파일 메타데이터 및 OCR 결과 |
| `parsed_registries` | 파싱된 등기부 표제부 구조 데이터 |
| `rights` | 개별 권리 관계 (갑구/을구 각 행) |
| `dividend_calculations` | 배당 계산 결과 헤더 |
| `dividend_distribution_items` | 채권자별 배당 명세 (계산 상세) |
| `payments` | 결제 트랜잭션 |
| `reports` | 생성된 리포트 + 접근 제어 |
| `audit_logs` | 감사 로그 (결제·열람 추적) |

---

## analysis_requests 상태 머신

```
pending → parsing → calculating → completed
                               → failed (언제든 전환 가능)
```

---

## DDL (PostgreSQL 14+)

```sql
-- ============================================================
-- 배당1초 (Dividend1s) — PostgreSQL DDL v1.0
-- 마이그레이션 파일: database/migrations/V1__init_schema.sql
-- ============================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- ============================================================
-- 1. USERS (회원)
-- ============================================================
CREATE TABLE users (
    id              UUID         PRIMARY KEY DEFAULT uuid_generate_v4(),
    email           VARCHAR(255) NOT NULL UNIQUE,
    name            VARCHAR(100) NOT NULL,
    company_name    VARCHAR(200),
    phone           VARCHAR(20),
    plan            VARCHAR(20)  NOT NULL DEFAULT 'free'
                    CHECK (plan IN ('free', 'pro', 'enterprise')),
    password_hash   VARCHAR(255),          -- NULL: OAuth2 소셜 로그인 사용자
    is_active       BOOLEAN      NOT NULL DEFAULT true,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_users_email ON users(email);


-- ============================================================
-- 2. ANALYSIS_REQUESTS (분석 요청 — 핵심 집계 엔티티)
-- ============================================================
CREATE TABLE analysis_requests (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id               UUID    NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    property_address      TEXT,
    property_type         VARCHAR(50),
    -- '아파트' | '빌라' | '오피스텔' | '상가' | '토지' | '기타'

    expected_winning_bid  BIGINT  NOT NULL CHECK (expected_winning_bid > 0),

    status                VARCHAR(20) NOT NULL DEFAULT 'pending'
                          CHECK (status IN
                            ('pending','parsing','calculating','completed','failed')),
    error_message         TEXT,

    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_ar_user_id    ON analysis_requests(user_id);
CREATE INDEX idx_ar_status     ON analysis_requests(status);
CREATE INDEX idx_ar_created_at ON analysis_requests(created_at DESC);


-- ============================================================
-- 3. DOCUMENTS (등기부등본 원본 파일)
-- ============================================================
CREATE TABLE documents (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id   UUID    NOT NULL
                          REFERENCES analysis_requests(id) ON DELETE CASCADE,

    file_name             VARCHAR(500) NOT NULL,
    storage_path          TEXT         NOT NULL,  -- Supabase Storage 경로
    file_size_bytes       INTEGER,
    mime_type             VARCHAR(100) DEFAULT 'application/pdf',

    raw_text              TEXT,                   -- OCR 추출 전체 텍스트
    parsing_status        VARCHAR(20) NOT NULL DEFAULT 'pending'
                          CHECK (parsing_status IN
                            ('pending','processing','completed','failed')),
    parsing_error         TEXT,
    parsing_started_at    TIMESTAMPTZ,
    parsing_completed_at  TIMESTAMPTZ,

    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_docs_ar_id          ON documents(analysis_request_id);
CREATE INDEX idx_docs_parsing_status ON documents(parsing_status);


-- ============================================================
-- 4. PARSED_REGISTRIES (파싱된 등기부 구조 데이터 — 표제부)
-- ============================================================
CREATE TABLE parsed_registries (
    id               UUID  PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id      UUID  NOT NULL UNIQUE REFERENCES documents(id) ON DELETE CASCADE,

    property_address TEXT,
    property_details JSONB,
    -- 예시: { "면적_m2": 84.51, "구조": "철근콘크리트",
    --         "용도": "아파트", "건물명": "래미안퍼스티지" }

    section_a_raw    JSONB,   -- 갑구 전체 원시 배열 (디버깅용)
    section_b_raw    JSONB,   -- 을구 전체 원시 배열 (디버깅용)

    parser_version   VARCHAR(20) NOT NULL,
    parsed_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- ============================================================
-- 5. RIGHTS (개별 권리 관계 — 갑구/을구 각 행)
-- ============================================================
CREATE TABLE rights (
    id                       UUID   PRIMARY KEY DEFAULT uuid_generate_v4(),
    parsed_registry_id       UUID   NOT NULL
                             REFERENCES parsed_registries(id) ON DELETE CASCADE,

    -- 구분
    section_type             CHAR(1) NOT NULL CHECK (section_type IN ('A','B')),
    -- A: 갑구(소유권 관련), B: 을구(소유권 외 권리)

    -- 등기 식별 정보
    registration_number      VARCHAR(50),   -- 순위번호
    receipt_number           VARCHAR(50),   -- 접수번호
    receipt_date             DATE,          -- 접수일자
    registration_cause_date  DATE,          -- 등기원인일자 (= 설정일자)
    registration_cause       VARCHAR(200),  -- 등기원인 텍스트

    -- 권리 유형 (표준화)
    right_type               VARCHAR(50) NOT NULL,
    -- 'mortgage'               → 근저당권
    -- 'fixed_mortgage'         → 저당권
    -- 'provisional_attachment' → 가압류
    -- 'attachment'             → 압류
    -- 'lease_right'            → 전세권
    -- 'superficies'            → 지상권
    -- 'ownership'              → 소유권보존
    -- 'ownership_transfer'     → 소유권이전
    -- 'other'
    right_type_label         VARCHAR(100),  -- 원문 명칭 그대로

    -- 관계자
    creditor_name            VARCHAR(200),  -- 채권자 / 권리자
    debtor_name              VARCHAR(200),  -- 채무자
    obligor_name             VARCHAR(200),  -- 근저당권 설정자

    -- 금액 (원 단위)
    max_claim_amount         BIGINT,        -- 채권최고액 (근저당)
    principal_amount         BIGINT,        -- 청구금액 / 전세금 / 원금

    -- 말소
    is_cancelled             BOOLEAN NOT NULL DEFAULT false,
    cancel_date              DATE,
    cancel_cause             VARCHAR(200),

    raw_data                 JSONB,         -- 파싱된 행 원시 데이터 전체

    -- AI 파싱 메타데이터 (Tier 1)
    confidence_score         INTEGER CHECK (confidence_score BETWEEN 0 AND 100),
                                            -- 파싱 신뢰도 (0-100)
    parsing_method           VARCHAR(20) NOT NULL DEFAULT 'regex',
                                            -- 'regex' | 'llm_fallback' | 'manual'

    sort_order               INTEGER,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_rights_registry_id   ON rights(parsed_registry_id);
CREATE INDEX idx_rights_section_type  ON rights(section_type);
CREATE INDEX idx_rights_right_type    ON rights(right_type);
CREATE INDEX idx_rights_receipt_date  ON rights(receipt_date);
CREATE INDEX idx_rights_is_cancelled  ON rights(is_cancelled);


-- ============================================================
-- 6. DIVIDEND_CALCULATIONS (배당 계산 결과 헤더)
-- ============================================================
CREATE TABLE dividend_calculations (
    id                       UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id      UUID    NOT NULL UNIQUE
                             REFERENCES analysis_requests(id) ON DELETE CASCADE,

    -- 계산 기준값
    expected_winning_bid     BIGINT  NOT NULL,
    auction_execution_cost   BIGINT,    -- 경매집행비용 (추정, 1순위)
    national_tax_amount      BIGINT,    -- 국세 당해세 (2순위)
    local_tax_amount         BIGINT,    -- 지방세 당해세 (2순위)

    -- 분석 대상 채권 (사용자가 매입 검토 중인 채권)
    target_right_id          UUID    REFERENCES rights(id),
    target_purchase_price    BIGINT,    -- 채권 매입가

    -- 법령 기준 파라미터
    calculation_params       JSONB,
    -- {
    --   "region": "seoul",
    --   "regulation_date": "2023-02-21",
    --   "small_tenant_threshold":    165000000,
    --   "small_tenant_max_dividend":  55000000
    -- }

    -- 계산 결과 요약
    total_distributable      BIGINT  NOT NULL,   -- 총 배당 가능금액
    total_distributed        BIGINT,             -- 실제 총 배당금
    remaining_after_dist     BIGINT,             -- 배당 후 잔여금

    -- 내 채권 예상 수익
    target_expected_dividend BIGINT,
    target_claim_amount      BIGINT,
    target_return_rate       NUMERIC(10, 4),     -- 수익률 (%)

    rule_engine_version      VARCHAR(20) NOT NULL,
    calculated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_dc_ar_id ON dividend_calculations(analysis_request_id);


-- ============================================================
-- 7. DIVIDEND_DISTRIBUTION_ITEMS (채권자별 배당 명세)
-- ============================================================
CREATE TABLE dividend_distribution_items (
    id                      UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    dividend_calculation_id UUID    NOT NULL
                            REFERENCES dividend_calculations(id) ON DELETE CASCADE,
    right_id                UUID    REFERENCES rights(id),
    -- NULL: 집행비용·세금처럼 rights 테이블과 무관한 항목

    item_type               VARCHAR(50) NOT NULL,
    -- 'execution_cost'          → 경매집행비용 (1순위)
    -- 'national_tax'            → 국세 당해세  (2순위)
    -- 'local_tax'               → 지방세 당해세 (2순위)
    -- 'small_tenant'            → 소액임차인 최우선변제 (3순위)
    -- 'wage_claim'              → 최우선 임금채권 (3순위)
    -- 'mortgage'                → 근저당 / 저당
    -- 'provisional_attachment'  → 가압류
    -- 'attachment'              → 압류
    -- 'lease_right'             → 전세권
    -- 'other'

    creditor_name           VARCHAR(200),
    priority_rank           INTEGER NOT NULL,        -- 배당 순위 (낮을수록 우선)

    -- 금액
    claimed_amount          BIGINT,                  -- 청구금액
    distributed_amount      BIGINT  NOT NULL,        -- 실제 배당금
    shortage_amount         BIGINT GENERATED ALWAYS AS (
                                COALESCE(claimed_amount, 0) - COALESCE(distributed_amount, 0)
                            ) STORED,                -- 미배당 잔액 (자동 계산)
    distribution_rate       NUMERIC(10, 4),          -- 배당률 (%)

    is_target               BOOLEAN NOT NULL DEFAULT false,  -- 분석 대상 채권 표시
    notes                   TEXT,
    sort_order              INTEGER NOT NULL
);
CREATE INDEX idx_ddi_calc_id  ON dividend_distribution_items(dividend_calculation_id);
CREATE INDEX idx_ddi_priority ON dividend_distribution_items(priority_rank);


-- ============================================================
-- 8. PAYMENTS (결제 트랜잭션)
-- ============================================================
CREATE TABLE payments (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id               UUID    NOT NULL REFERENCES users(id),
    analysis_request_id   UUID    NOT NULL REFERENCES analysis_requests(id),

    payment_provider      VARCHAR(20) NOT NULL
                          CHECK (payment_provider IN ('toss','portone')),
    order_id              VARCHAR(200) NOT NULL UNIQUE,   -- 내부 주문번호
    payment_key           VARCHAR(200),                   -- Toss paymentKey
    imp_uid               VARCHAR(200),                   -- PortOne imp_uid

    amount                INTEGER NOT NULL CHECK (amount > 0),
    currency              VARCHAR(10) NOT NULL DEFAULT 'KRW',

    status                VARCHAR(20) NOT NULL DEFAULT 'pending'
                          CHECK (status IN
                            ('pending','completed','failed','cancelled','refunded')),
    failed_reason         TEXT,
    paid_at               TIMESTAMPTZ,
    raw_response          JSONB,   -- 결제사 원본 응답 (감사용, 민감 정보 저장 금지)

    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payments_user_id ON payments(user_id);
CREATE INDEX idx_payments_ar_id   ON payments(analysis_request_id);
CREATE INDEX idx_payments_order_id ON payments(order_id);
CREATE INDEX idx_payments_status   ON payments(status);


-- ============================================================
-- 9. REPORTS (생성 리포트 — 접근 제어)
-- ============================================================
CREATE TABLE reports (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id   UUID    NOT NULL UNIQUE
                          REFERENCES analysis_requests(id) ON DELETE CASCADE,
    payment_id            UUID    REFERENCES payments(id),

    storage_path          TEXT,            -- Supabase Storage PDF 경로
    file_size_bytes       INTEGER,

    is_accessible         BOOLEAN NOT NULL DEFAULT false,   -- 결제 완료 후 true
    first_accessed_at     TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ,     -- 다운로드 만료일

    report_version        VARCHAR(20),
    generated_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_reports_ar_id         ON reports(analysis_request_id);
CREATE INDEX idx_reports_is_accessible ON reports(is_accessible);


-- ============================================================
-- 10. AUDIT_LOGS (감사 로그)
-- ============================================================
CREATE TABLE audit_logs (
    id          BIGSERIAL    PRIMARY KEY,
    user_id     UUID         REFERENCES users(id),
    action      VARCHAR(50)  NOT NULL,
    -- 'upload_document' | 'start_analysis' | 'complete_payment'
    -- | 'access_report'  | 'download_report'
    entity_type VARCHAR(50),
    entity_id   UUID,
    ip_address  INET,
    user_agent  TEXT,
    metadata    JSONB,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_user_id    ON audit_logs(user_id);
CREATE INDEX idx_audit_action     ON audit_logs(action);
CREATE INDEX idx_audit_created_at ON audit_logs(created_at DESC);


-- ============================================================
-- TRIGGER: updated_at 자동 갱신
-- ============================================================
CREATE OR REPLACE FUNCTION fn_update_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION fn_update_updated_at();

CREATE TRIGGER trg_ar_updated_at
    BEFORE UPDATE ON analysis_requests
    FOR EACH ROW EXECUTE FUNCTION fn_update_updated_at();

CREATE TRIGGER trg_payments_updated_at
    BEFORE UPDATE ON payments
    FOR EACH ROW EXECUTE FUNCTION fn_update_updated_at();
```

---

## 스키마 설계 결정 사항 (ADR)

| 결정 | 선택 | 이유 |
|------|------|------|
| 권리 관계 저장 방식 | `rights` 정규화 테이블 + `raw_data JSONB` | 배당 계산 쿼리 성능 + 파싱 재현 가능성 |
| 배당 결과 분리 | 헤더(`dividend_calculations`) + 명세(`distribution_items`) | 채권자 수 증가에 독립적 |
| `shortage_amount` | `GENERATED ALWAYS AS ... STORED` | 계산 로직 DB 고정 → 버그 방지 |
| `payments.raw_response` | JSONB | 결제사 응답 원문 보존 (검증·분쟁 대응) |
| `audit_logs.id` | BIGSERIAL (UUID 아님) | 삽입 성능 + 시간순 정렬 최적화 |
| Paywall 제어 | `reports.is_accessible` flag | 결제 Webhook이 원자적으로 flip |

---

## 마이그레이션 버전 이력

| 버전 | 파일명 | 내용 |
|------|--------|------|
| V1 | `V1__init_schema.sql` | 초기 전체 스키마 생성 |
| V2 | `V2__add_password_hash_to_users.sql` | users 테이블 password_hash 컬럼 추가 |
| V4 | `V4__add_ai_parsing_fields_to_rights.sql` | rights 테이블 confidence_score, parsing_method 컬럼 추가 |
