export const API_URL =
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";

export const TOSS_CLIENT_KEY =
  process.env.NEXT_PUBLIC_TOSS_CLIENT_KEY || "";

export const MAX_FILE_SIZE_MB = 20;
export const MAX_FILE_SIZE_BYTES = MAX_FILE_SIZE_MB * 1024 * 1024;

export const PROPERTY_TYPES = [
  { value: "아파트", label: "아파트" },
  { value: "빌라", label: "빌라" },
  { value: "오피스텔", label: "오피스텔" },
  { value: "상가", label: "상가" },
  { value: "토지", label: "토지" },
  { value: "기타", label: "기타" },
] as const;

export const RIGHT_TYPE_LABELS: Record<string, string> = {
  mortgage: "근저당권",
  fixed_mortgage: "저당권",
  provisional_attachment: "가압류",
  attachment: "압류",
  lease_right: "전세권",
  superficies: "지상권",
  ownership: "소유권보존",
  ownership_transfer: "소유권이전",
  other: "기타",
};

export const ITEM_TYPE_LABELS: Record<string, string> = {
  execution_cost: "경매집행비용",
  national_tax: "국세 당해세",
  local_tax: "지방세 당해세",
  small_tenant: "소액임차인 최우선변제",
  wage_claim: "최우선 임금채권",
  mortgage: "근저당/저당",
  provisional_attachment: "가압류",
  attachment: "압류",
  lease_right: "전세권",
  other: "기타",
};

export const PARSING_METHOD_LABELS: Record<string, string> = {
  regex: "자동 파싱",
  llm_fallback: "AI 파싱",
  manual: "수동 입력",
};

export const LOW_CONFIDENCE_THRESHOLD = 70;

export const ANALYSIS_STATUS_LABELS: Record<string, string> = {
  pending: "대기 중",
  parsing: "문서 분석 중",
  calculating: "배당 계산 중",
  completed: "완료",
  failed: "실패",
};
