-- ============================================================
-- 배당1초 (Dividend1s) — PostgreSQL DDL v1.0
-- Migration: V1__init_schema.sql
-- 작성일: 2026-02-24
-- 참고: docs/03-db-schema.md
-- ============================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- ============================================================
-- 1. USERS
-- ============================================================
CREATE TABLE users (
    id              UUID         PRIMARY KEY DEFAULT uuid_generate_v4(),
    email           VARCHAR(255) NOT NULL UNIQUE,
    name            VARCHAR(100) NOT NULL,
    company_name    VARCHAR(200),
    phone           VARCHAR(20),
    plan            VARCHAR(20)  NOT NULL DEFAULT 'free'
                    CHECK (plan IN ('free', 'pro', 'enterprise')),
    is_active       BOOLEAN      NOT NULL DEFAULT true,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_users_email ON users(email);

-- ============================================================
-- 2. ANALYSIS_REQUESTS
-- ============================================================
CREATE TABLE analysis_requests (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id               UUID    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    property_address      TEXT,
    property_type         VARCHAR(50),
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
-- 3. DOCUMENTS
-- ============================================================
CREATE TABLE documents (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id   UUID    NOT NULL
                          REFERENCES analysis_requests(id) ON DELETE CASCADE,
    file_name             VARCHAR(500) NOT NULL,
    storage_path          TEXT         NOT NULL,
    file_size_bytes       INTEGER,
    mime_type             VARCHAR(100) DEFAULT 'application/pdf',
    raw_text              TEXT,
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
-- 4. PARSED_REGISTRIES
-- ============================================================
CREATE TABLE parsed_registries (
    id               UUID  PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id      UUID  NOT NULL UNIQUE REFERENCES documents(id) ON DELETE CASCADE,
    property_address TEXT,
    property_details JSONB,
    section_a_raw    JSONB,
    section_b_raw    JSONB,
    parser_version   VARCHAR(20) NOT NULL,
    parsed_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
-- 5. RIGHTS
-- ============================================================
CREATE TABLE rights (
    id                       UUID   PRIMARY KEY DEFAULT uuid_generate_v4(),
    parsed_registry_id       UUID   NOT NULL
                             REFERENCES parsed_registries(id) ON DELETE CASCADE,
    section_type             CHAR(1) NOT NULL CHECK (section_type IN ('A','B')),
    registration_number      VARCHAR(50),
    receipt_number           VARCHAR(50),
    receipt_date             DATE,
    registration_cause_date  DATE,
    registration_cause       VARCHAR(200),
    right_type               VARCHAR(50) NOT NULL,
    right_type_label         VARCHAR(100),
    creditor_name            VARCHAR(200),
    debtor_name              VARCHAR(200),
    obligor_name             VARCHAR(200),
    max_claim_amount         BIGINT,
    principal_amount         BIGINT,
    is_cancelled             BOOLEAN NOT NULL DEFAULT false,
    cancel_date              DATE,
    cancel_cause             VARCHAR(200),
    raw_data                 JSONB,
    sort_order               INTEGER,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_rights_registry_id   ON rights(parsed_registry_id);
CREATE INDEX idx_rights_section_type  ON rights(section_type);
CREATE INDEX idx_rights_right_type    ON rights(right_type);
CREATE INDEX idx_rights_receipt_date  ON rights(receipt_date);
CREATE INDEX idx_rights_is_cancelled  ON rights(is_cancelled);

-- ============================================================
-- 6. DIVIDEND_CALCULATIONS
-- ============================================================
CREATE TABLE dividend_calculations (
    id                       UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id      UUID    NOT NULL UNIQUE
                             REFERENCES analysis_requests(id) ON DELETE CASCADE,
    expected_winning_bid     BIGINT  NOT NULL,
    auction_execution_cost   BIGINT,
    national_tax_amount      BIGINT,
    local_tax_amount         BIGINT,
    target_right_id          UUID    REFERENCES rights(id),
    target_purchase_price    BIGINT,
    calculation_params       JSONB,
    total_distributable      BIGINT  NOT NULL,
    total_distributed        BIGINT,
    remaining_after_dist     BIGINT,
    target_expected_dividend BIGINT,
    target_claim_amount      BIGINT,
    target_return_rate       NUMERIC(10, 4),
    rule_engine_version      VARCHAR(20) NOT NULL,
    calculated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_dc_ar_id ON dividend_calculations(analysis_request_id);

-- ============================================================
-- 7. DIVIDEND_DISTRIBUTION_ITEMS
-- ============================================================
CREATE TABLE dividend_distribution_items (
    id                      UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    dividend_calculation_id UUID    NOT NULL
                            REFERENCES dividend_calculations(id) ON DELETE CASCADE,
    right_id                UUID    REFERENCES rights(id),
    item_type               VARCHAR(50) NOT NULL,
    creditor_name           VARCHAR(200),
    priority_rank           INTEGER NOT NULL,
    claimed_amount          BIGINT,
    distributed_amount      BIGINT  NOT NULL,
    shortage_amount         BIGINT GENERATED ALWAYS AS (
                                COALESCE(claimed_amount, 0) - COALESCE(distributed_amount, 0)
                            ) STORED,
    distribution_rate       NUMERIC(10, 4),
    is_target               BOOLEAN NOT NULL DEFAULT false,
    notes                   TEXT,
    sort_order              INTEGER NOT NULL
);
CREATE INDEX idx_ddi_calc_id  ON dividend_distribution_items(dividend_calculation_id);
CREATE INDEX idx_ddi_priority ON dividend_distribution_items(priority_rank);

-- ============================================================
-- 8. PAYMENTS
-- ============================================================
CREATE TABLE payments (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id               UUID    NOT NULL REFERENCES users(id),
    analysis_request_id   UUID    NOT NULL REFERENCES analysis_requests(id),
    payment_provider      VARCHAR(20) NOT NULL
                          CHECK (payment_provider IN ('toss','portone')),
    order_id              VARCHAR(200) NOT NULL UNIQUE,
    payment_key           VARCHAR(200),
    imp_uid               VARCHAR(200),
    amount                INTEGER NOT NULL CHECK (amount > 0),
    currency              VARCHAR(10) NOT NULL DEFAULT 'KRW',
    status                VARCHAR(20) NOT NULL DEFAULT 'pending'
                          CHECK (status IN
                            ('pending','completed','failed','cancelled','refunded')),
    failed_reason         TEXT,
    paid_at               TIMESTAMPTZ,
    raw_response          JSONB,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payments_user_id  ON payments(user_id);
CREATE INDEX idx_payments_ar_id    ON payments(analysis_request_id);
CREATE INDEX idx_payments_order_id ON payments(order_id);
CREATE INDEX idx_payments_status   ON payments(status);

-- ============================================================
-- 9. REPORTS
-- ============================================================
CREATE TABLE reports (
    id                    UUID    PRIMARY KEY DEFAULT uuid_generate_v4(),
    analysis_request_id   UUID    NOT NULL UNIQUE
                          REFERENCES analysis_requests(id) ON DELETE CASCADE,
    payment_id            UUID    REFERENCES payments(id),
    storage_path          TEXT,
    file_size_bytes       INTEGER,
    is_accessible         BOOLEAN NOT NULL DEFAULT false,
    first_accessed_at     TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ,
    report_version        VARCHAR(20),
    generated_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_reports_ar_id         ON reports(analysis_request_id);
CREATE INDEX idx_reports_is_accessible ON reports(is_accessible);

-- ============================================================
-- 10. AUDIT_LOGS
-- ============================================================
CREATE TABLE audit_logs (
    id          BIGSERIAL    PRIMARY KEY,
    user_id     UUID         REFERENCES users(id),
    action      VARCHAR(50)  NOT NULL,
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
-- TRIGGERS: updated_at 자동 갱신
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
