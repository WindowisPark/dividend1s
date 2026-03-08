// API 계약서 (docs/05-api-contracts.md) 기반 TypeScript 인터페이스

// ── 공통 ──
export interface ApiResponse<T> {
  success: boolean;
  data: T | null;
  error: { code: string; message: string } | null;
}

// ── 인증 ──
export interface SignupRequest {
  email: string;
  password: string;
  name: string;
  company_name?: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthData {
  user_id?: string;
  access_token: string;
  expires_in?: number;
}

// ── 분석 ──
export interface AnalysisCreateData {
  analysis_id: string;
  status: AnalysisStatus;
}

export type AnalysisStatus =
  | "pending"
  | "parsing"
  | "calculating"
  | "completed"
  | "failed";

export interface AnalysisStatusData {
  analysis_id: string;
  status: AnalysisStatus;
  property_address: string | null;
  expected_winning_bid: number;
  created_at: string;
}

export interface AnalysisResultPreview {
  analysis_id: string;
  property_address: string | null;
  rights_count: number;
  is_payment_required: boolean;
  preview: {
    expected_winning_bid: number;
    total_rights: number;
    rights_summary: string[];
  };
}

// ── SSE ──
export interface SseStatusEvent {
  status: AnalysisStatus;
  progress: number;
}

// ── 결제 ──
export interface PaymentPrepareRequest {
  analysis_id: string;
  payment_provider: "toss" | "portone";
}

export interface PaymentPrepareData {
  order_id: string;
  amount: number;
  order_name: string;
}

export interface PaymentConfirmRequest {
  payment_key: string;
  order_id: string;
  amount: number;
}

export interface PaymentConfirmData {
  payment_id: string;
  status: string;
}

// ── 리포트 ──
export interface DistributionItem {
  priority_rank: number;
  item_type: string;
  creditor_name: string;
  claimed_amount: number | null;
  distributed_amount: number;
  shortage_amount: number;
  distribution_rate: number | null;
  is_target: boolean;
  notes: string | null;
}

export interface RightItem {
  section_type: "A" | "B";
  registration_number: string | null;
  receipt_date: string | null;
  right_type: string;
  right_type_label: string | null;
  creditor_name: string | null;
  max_claim_amount: number | null;
  principal_amount: number | null;
  is_cancelled: boolean;
  confidence_score: number | null;
  parsing_method: string | null;
}

export interface ReportData {
  analysis_id: string;
  property: {
    address: string | null;
    details: Record<string, unknown>;
  };
  rights: RightItem[];
  dividend_calculation: {
    expected_winning_bid: number;
    total_distributable: number;
    total_distributed: number;
    remaining_after_dist: number;
    distribution_items: DistributionItem[];
    target_expected_dividend: number | null;
    target_return_rate: number | null;
  };
}

export interface DownloadUrlData {
  download_url: string;
  expires_at: string;
}
