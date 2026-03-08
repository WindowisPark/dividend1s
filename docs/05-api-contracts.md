# 05-api-contracts.md — 서비스 간 API 계약

> **상태: 🚧 초안**
> 새 엔드포인트 추가 시 코드 작성 전에 이 문서를 먼저 업데이트하세요.
> 엔드포인트 경로·파라미터명은 이 문서가 최종 기준입니다.

---

## Base URL 규칙

| 서비스 | Dev | Prod |
|--------|-----|------|
| Core API | `http://localhost:8080` | `https://api.dividend1s.com` |
| Parsing Service | `http://localhost:8000` | `https://parsing.internal.dividend1s.com` |

---

## 공통 규약

### 인증
- 모든 API: `Authorization: Bearer {JWT}` 헤더 필수 (공개 엔드포인트 제외)
- Parsing Service: 추가로 `X-Internal-Token: {PARSING_SERVICE_TOKEN}` 헤더 필수

### 공통 응답 구조
```json
{
  "success": true,
  "data": { ... },
  "error": null
}
```
```json
{
  "success": false,
  "data": null,
  "error": {
    "code": "PARSING_FAILED",
    "message": "PDF 파싱 중 오류가 발생했습니다."
  }
}
```

### 에러 코드 목록
| 코드 | HTTP | 설명 |
|------|------|------|
| `UNAUTHORIZED` | 401 | 인증 토큰 없음 또는 만료 |
| `FORBIDDEN` | 403 | 권한 없음 (다른 사용자의 리소스) |
| `NOT_FOUND` | 404 | 리소스 없음 |
| `ANALYSIS_NOT_COMPLETED` | 400 | 분석이 완료되지 않은 상태에서 접근 |
| `PAYMENT_REQUIRED` | 402 | 결제 전 리포트 접근 시도 |
| `PARSING_FAILED` | 422 | PDF 파싱 실패 |
| `INVALID_FILE_TYPE` | 400 | PDF 이외 파일 업로드 |
| `FILE_TOO_LARGE` | 413 | 파일 크기 초과 (최대 20MB) |

---

## Core API — Frontend 연동

### 인증

#### POST /api/v1/auth/signup
회원가입

**Request Body:**
```json
{
  "email": "user@example.com",
  "password": "string",
  "name": "홍길동",
  "company_name": "투자법인A"
}
```
**Response:** `201 Created`
```json
{
  "success": true,
  "data": { "user_id": "uuid", "access_token": "jwt" }
}
```

#### POST /api/v1/auth/login
로그인

**Request Body:**
```json
{ "email": "string", "password": "string" }
```
**Response:** `200 OK`
```json
{
  "success": true,
  "data": { "access_token": "jwt", "expires_in": 3600 }
}
```

---

### 분석 요청

#### POST /api/v1/analyses
분석 요청 생성 + 문서 업로드 (multipart)

**Request:** `multipart/form-data`
| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `file` | File | ✅ | 등기부등본 PDF (최대 20MB) |
| `expected_winning_bid` | Long | ✅ | 예상 낙찰가 (원, 양수) |
| `property_type` | String | — | 아파트/빌라/오피스텔/상가/토지/기타 |
| `national_tax_amount` | Long | — | 국세 당해세 (미입력 시 0원) |
| `local_tax_amount` | Long | — | 지방세 당해세 (미입력 시 0원) |
| `small_tenant_count` | Integer | — | 소액임차인 수 (미입력 시 0) |

**Response:** `202 Accepted`
```json
{
  "success": true,
  "data": {
    "analysis_id": "uuid",
    "status": "parsing"
  }
}
```

#### GET /api/v1/analyses/{analysis_id}
분석 요청 상태 조회

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "analysis_id": "uuid",
    "status": "completed",
    "property_address": "서울시 서초구 반포동 ...",
    "expected_winning_bid": 500000000,
    "created_at": "2026-02-24T12:00:00Z"
  }
}
```

#### GET /api/v1/analyses/{analysis_id}/status/stream
분석 상태 실시간 구독 (SSE)

**Response:** `text/event-stream`
```
event: status
data: {"status": "parsing", "progress": 30}

event: status
data: {"status": "calculating", "progress": 70}

event: status
data: {"status": "completed", "progress": 100}
```

#### GET /api/v1/analyses/{analysis_id}/result
분석 결과 미리보기 (결제 전 요약만 반환)

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "analysis_id": "uuid",
    "property_address": "서울시 서초구 반포동 ...",
    "rights_count": 5,
    "is_payment_required": true,
    "preview": {
      "expected_winning_bid": 500000000,
      "total_rights": 5,
      "rights_summary": ["근저당권 2건", "가압류 1건", "압류 1건"]
    }
  }
}
```

---

### 결제

#### POST /api/v1/payments/prepare
결제 준비 (주문번호 생성)

**Request Body:**
```json
{ "analysis_id": "uuid", "payment_provider": "toss" }
```
**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "order_id": "DIV1S-20260224-XXXXXXXX",
    "amount": 9900,
    "order_name": "배당1초 분석 리포트"
  }
}
```

> `amount`는 환경변수 `REPORT_PRICE`에서 결정됩니다 (기본값: 9900).

#### POST /api/v1/payments/confirm
결제 확인 (Toss 결제 성공 후 프론트에서 호출)

**Request Body:**
```json
{
  "payment_key": "string",
  "order_id": "string",
  "amount": 9900
}
```
**Response:** `200 OK`
```json
{
  "success": true,
  "data": { "payment_id": "uuid", "status": "completed" }
}
```

#### POST /api/v1/payments/webhook/toss
Toss Payments Webhook 수신 (Toss가 직접 호출)

> 이 엔드포인트는 JWT 인증 없이 Toss IP + HMAC 시그니처로 검증

---

### 리포트

#### GET /api/v1/reports/{analysis_id}
리포트 전체 조회 (결제 완료 후 접근 가능)

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "analysis_id": "uuid",
    "property": { ... },
    "rights": [ ... ],
    "dividend_calculation": {
      "expected_winning_bid": 500000000,
      "distribution_items": [
        {
          "priority_rank": 1,
          "item_type": "execution_cost",
          "creditor_name": "경매집행비용",
          "claimed_amount": 3000000,
          "distributed_amount": 3000000,
          "shortage_amount": 0
        },
        ...
      ],
      "target_expected_dividend": 120000000,
      "target_return_rate": 12.50
    }
  }
}
```

#### GET /api/v1/reports/{analysis_id}/download
리포트 PDF 다운로드 URL 발급 (Signed URL, 10분 유효)

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "download_url": "https://...",
    "expires_at": "2026-02-24T12:10:00Z"
  }
}
```

---

## Parsing Service — Core API 연동 (Internal)

### POST /parse/registry
등기부등본 PDF 파싱 요청

**Headers:**
```
X-Internal-Token: {PARSING_SERVICE_TOKEN}
Content-Type: multipart/form-data
```

**Request:** `multipart/form-data`
| 필드 | 타입 | 설명 |
|------|------|------|
| `file` | File | PDF 원본 |
| `analysis_id` | String | 추적용 |

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "parser_version": "1.0.0",
    "property_address": "서울시 서초구 반포동 1-1 래미안퍼스티지 제101동 제5층 제501호",
    "property_details": {
      "면적_m2": 84.51,
      "구조": "철근콘크리트",
      "용도": "아파트"
    },
    "section_a_raw": [ ... ],
    "section_b_raw": [ ... ],
    "rights": [
      {
        "section_type": "B",
        "registration_number": "1",
        "receipt_date": "2018-03-15",
        "registration_cause_date": "2018-03-10",
        "registration_cause": "설정",
        "right_type": "mortgage",
        "right_type_label": "근저당권설정",
        "creditor_name": "국민은행",
        "debtor_name": "홍길동",
        "max_claim_amount": 360000000,
        "is_cancelled": false,
        "confidence_score": 95,
        "parsing_method": "regex",
        "sort_order": 1,
        "raw_data": { ... }
      }
    ]
  }
}
```

**에러 응답:** `422 Unprocessable Entity`
```json
{
  "success": false,
  "data": null,
  "error": {
    "code": "PARSING_FAILED",
    "message": "갑구/을구 섹션을 찾을 수 없습니다.",
    "detail": "..."
  }
}
```

---

## API 버전 정책

- URL 경로에 버전 명시: `/api/v1/...`
- Breaking Change 발생 시 `/api/v2/...` 신규 버전 운영
- 구버전은 최소 3개월 deprecation 기간 후 제거
