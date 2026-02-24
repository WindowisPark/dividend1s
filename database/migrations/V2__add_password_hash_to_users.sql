-- users 테이블에 인증용 password_hash 컬럼 추가
-- OAuth2 소셜 로그인 사용자는 NULL 허용
ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(255);
