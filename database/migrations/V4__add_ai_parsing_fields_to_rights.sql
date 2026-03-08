-- ============================================================
-- V4: rights 테이블에 AI 파싱 메타데이터 컬럼 추가
-- - confidence_score: 파싱 신뢰도 (0-100)
-- - parsing_method: 파싱 방식 (regex / llm_fallback / manual)
-- ============================================================

ALTER TABLE rights
    ADD COLUMN confidence_score INTEGER CHECK (confidence_score BETWEEN 0 AND 100);

ALTER TABLE rights
    ADD COLUMN parsing_method VARCHAR(20) NOT NULL DEFAULT 'regex';
