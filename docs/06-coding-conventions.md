# 06-coding-conventions.md — 코딩 규칙

> **상태: 🚧 초안**
> 각 서비스별 폴더 구조·네이밍·패턴을 정의합니다.
> 새 파일 생성 전 이 문서의 폴더 구조를 먼저 확인하세요.

---

## 공통 규칙

- 모든 날짜/시간은 **UTC** 기준으로 저장, 프론트에서 KST 변환
- 금액은 항상 **원(KRW) 단위 정수(Long/BIGINT)** 로 저장 (소수점 금지)
- UUID는 DB에서 `uuid_generate_v4()`로 생성 (애플리케이션 생성 지양)
- 민감 정보(비밀번호, 카드번호 등)는 절대 로그에 출력 금지
- API 응답에 DB 내부 ID(UUID) 그대로 노출 허용 (난독화 불필요)

---

## Frontend (Next.js)

### 폴더 구조
```
frontend/
├── src/
│   ├── app/                     # App Router 페이지
│   │   ├── (auth)/
│   │   │   ├── login/page.tsx
│   │   │   └── signup/page.tsx
│   │   ├── upload/page.tsx      # Step 1: PDF 업로드
│   │   ├── analysis/
│   │   │   └── [id]/page.tsx    # Step 2: 분석 진행 상태
│   │   ├── payment/
│   │   │   └── [id]/page.tsx    # Step 3: 결제 Paywall
│   │   └── report/
│   │       └── [id]/page.tsx    # Step 4: 결과 리포트
│   ├── components/
│   │   ├── ui/                  # shadcn/ui 기본 컴포넌트
│   │   ├── upload/              # 업로드 관련 컴포넌트
│   │   ├── analysis/            # 분석 상태 컴포넌트
│   │   ├── payment/             # 결제 관련 컴포넌트
│   │   └── report/              # 리포트 컴포넌트
│   ├── lib/
│   │   ├── api.ts               # Axios 인스턴스 + 인터셉터
│   │   ├── utils.ts             # 공통 유틸 (금액 포맷 등)
│   │   └── constants.ts         # 상수 (배당 순위 라벨 등)
│   ├── hooks/
│   │   ├── useAnalysisStatus.ts # SSE 상태 구독 훅
│   │   └── usePayment.ts        # 결제 처리 훅
│   ├── stores/
│   │   └── authStore.ts         # Zustand 인증 상태
│   └── types/
│       └── index.ts             # 공통 타입 정의
```

### 네이밍 규칙
- 컴포넌트: PascalCase (`AnalysisStatusCard.tsx`)
- 훅: camelCase with `use` prefix (`useAnalysisStatus.ts`)
- 유틸 함수: camelCase (`formatKRW`, `formatDate`)
- 상수: UPPER_SNAKE_CASE (`MAX_FILE_SIZE_MB`)
- API 함수: camelCase with HTTP verb (`postAnalysis`, `getReport`)

### 금액 포맷 유틸 (반드시 사용)
```typescript
// lib/utils.ts
export const formatKRW = (amount: number): string =>
  new Intl.NumberFormat('ko-KR', { style: 'currency', currency: 'KRW' }).format(amount);
```

---

## Backend Core (Java Spring Boot)

### 폴더 구조
```
backend-core/
└── src/main/java/com/dividend1s/
    ├── DividendApplication.java         # 메인 클래스
    ├── common/
    │   ├── response/ApiResponse.java    # 공통 응답 래퍼
    │   ├── exception/                   # 커스텀 예외 클래스
    │   └── config/                      # Spring 설정 클래스
    ├── auth/
    │   ├── controller/AuthController.java
    │   ├── service/AuthService.java
    │   ├── dto/                         # Request/Response DTO
    │   └── entity/User.java
    ├── analysis/
    │   ├── controller/AnalysisController.java
    │   ├── service/AnalysisService.java
    │   ├── service/AnalysisOrchestrator.java
    │   ├── repository/AnalysisRequestRepository.java
    │   ├── dto/
    │   └── entity/AnalysisRequest.java
    ├── parsing/
    │   └── client/ParsingServiceClient.java   # FastAPI 호출 클라이언트
    ├── ruleengine/
    │   ├── DividendRuleEngine.java             # 배당 계산 핵심 로직
    │   ├── DividendCalculator.java
    │   └── model/                             # Rule Engine 내부 모델
    ├── payment/
    │   ├── controller/PaymentController.java
    │   ├── service/PaymentService.java
    │   ├── service/TossPaymentService.java
    │   └── entity/Payment.java
    └── report/
        ├── service/ReportService.java
        └── generator/PdfReportGenerator.java
```

### 네이밍 규칙
- 클래스: PascalCase
- 메서드/변수: camelCase
- 상수: UPPER_SNAKE_CASE
- DB 엔티티: 테이블명 PascalCase (`AnalysisRequest.java` ↔ `analysis_requests`)
- DTO: 용도 명시 (`AnalysisCreateRequest`, `AnalysisStatusResponse`)
- Repository: `{Entity}Repository` (JpaRepository 상속)

### 필수 패턴
```java
// 공통 API 응답 래퍼 — 모든 컨트롤러에서 사용
@Getter
public class ApiResponse<T> {
    private final boolean success;
    private final T data;
    private final ErrorResponse error;

    public static <T> ApiResponse<T> ok(T data) { ... }
    public static <T> ApiResponse<T> error(String code, String message) { ... }
}
```

### 배당 금액 처리
- 금액 계산 시 `BigDecimal` 사용 (부동소수점 오차 방지)
- DB 저장 시 `long` (원 단위 정수)으로 변환
- 수익률 계산: `BigDecimal.divide()` scale=4, `ROUND_HALF_UP`

---

## Backend Parsing (Python FastAPI)

### 폴더 구조
```
backend-parsing/
├── app/
│   ├── main.py                          # FastAPI 앱 초기화
│   ├── routers/
│   │   └── parse.py                     # /parse 엔드포인트
│   ├── services/
│   │   ├── pdf_extractor.py             # pdfplumber 텍스트 추출
│   │   ├── ocr_service.py               # Tesseract/Vision 폴백
│   │   └── registry_parser.py           # 권리 관계 파싱 로직
│   ├── normalizer/
│   │   └── rights_normalizer.py         # JSON 정규화 + right_type 매핑
│   ├── models/
│   │   ├── request.py                   # Pydantic 요청 모델
│   │   └── response.py                  # Pydantic 응답 모델 (rights[] 스키마)
│   ├── config.py                        # 환경변수 설정
│   └── auth.py                          # X-Internal-Token 검증
├── tests/
│   ├── fixtures/                        # 테스트용 샘플 PDF
│   └── test_registry_parser.py
├── pyproject.toml
└── Dockerfile
```

### 네이밍 규칙
- 파일/변수/함수: snake_case
- 클래스: PascalCase
- 상수: UPPER_SNAKE_CASE
- Pydantic 모델 필드: snake_case (JS쪽 camelCase 변환은 `alias_generator` 사용)

### 파싱 파이프라인 규칙
1. pdfplumber로 텍스트 추출 시도
2. 추출 텍스트가 500자 미만이면 OCR 폴백 (이미지 PDF 판단)
3. 갑구/을구 섹션 분리 후 행 단위 파싱
4. `right_type` 매핑: 원문 텍스트 → 표준 enum 값 (`docs/03-db-schema.md` 참고)
5. `is_cancelled` 판단: "말소" 문자열 포함 여부 + 말소원인 추출

### 응답 모델 (Pydantic) — docs/05-api-contracts.md와 동기화 필수
```python
class RightItem(BaseModel):
    section_type: Literal["A", "B"]
    registration_number: Optional[str]
    receipt_date: Optional[date]
    registration_cause_date: Optional[date]
    registration_cause: Optional[str]
    right_type: str
    right_type_label: Optional[str]
    creditor_name: Optional[str]
    debtor_name: Optional[str]
    max_claim_amount: Optional[int]   # 원 단위
    principal_amount: Optional[int]   # 원 단위
    is_cancelled: bool = False
    cancel_date: Optional[date]
    cancel_cause: Optional[str]
    sort_order: int
    raw_data: dict
```

---

## Database (마이그레이션 규칙)

### 파일 네이밍 (Flyway)
```
database/migrations/
├── V1__init_schema.sql
├── V2__add_property_details_to_ar.sql
├── V3__add_index_rights_creditor.sql
└── ...
```

- `V{버전}__{설명}.sql` 형식 (`__` 언더스코어 두 개)
- 설명은 snake_case, 영어
- 한 파일에 하나의 변경 단위만 포함
- **절대 기존 마이그레이션 파일을 수정하지 말 것** (새 파일 추가)

### 컬럼 추가 시 패턴
```sql
-- 항상 DEFAULT 값과 함께 NOT NULL 컬럼 추가
ALTER TABLE analysis_requests
    ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'web';
```

---

## Git 커밋 메시지 규칙

```
feat: 분석 상태 SSE 스트리밍 구현
fix: 근저당 채권최고액 파싱 오류 수정
docs: API 계약서 결제 엔드포인트 추가
schema: rights 테이블 cancel_cause 컬럼 추가
refactor: Rule Engine 배당 계산 로직 분리
test: 을구 파싱 단위 테스트 추가
chore: Gradle 의존성 업데이트
```

접두사: `feat` | `fix` | `docs` | `schema` | `refactor` | `test` | `chore`
