"use client";

import { useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import api from "@/lib/api";
import { TOSS_CLIENT_KEY } from "@/lib/constants";
import { formatKRW } from "@/lib/utils";
import { usePaymentPrepare, usePaymentConfirm } from "@/hooks/usePayment";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Shield, FileText, CreditCard } from "lucide-react";
import type { ApiResponse, AnalysisResultPreview } from "@/types";

export default function PaymentPage() {
  const params = useParams();
  const router = useRouter();
  const analysisId = params.id as string;
  const prepareMutation = usePaymentPrepare();
  const confirmMutation = usePaymentConfirm();
  const [error, setError] = useState("");

  const { data: preview } = useQuery({
    queryKey: ["analysis-result", analysisId],
    queryFn: async () => {
      const { data } = await api.get<ApiResponse<AnalysisResultPreview>>(
        `/api/v1/analyses/${analysisId}/result`
      );
      return data.data!;
    },
    enabled: !!analysisId,
  });

  const handlePayment = async () => {
    setError("");
    try {
      const prepareData = await prepareMutation.mutateAsync({
        analysisId,
        paymentProvider: "toss",
      });

      // Load Toss Payments SDK
      if (!TOSS_CLIENT_KEY) {
        // Dev mode: skip actual payment, just confirm
        const result = await confirmMutation.mutateAsync({
          payment_key: "test_" + Date.now(),
          order_id: prepareData.order_id,
          amount: prepareData.amount,
        });
        if (result.status === "completed") {
          router.push(`/report/${analysisId}`);
        }
        return;
      }

      const { loadTossPayments } = await import("@tosspayments/payment-sdk");
      const tossPayments = await loadTossPayments(TOSS_CLIENT_KEY);

      await tossPayments.requestPayment("카드", {
        amount: prepareData.amount,
        orderId: prepareData.order_id,
        orderName: prepareData.order_name,
        successUrl: `${window.location.origin}/payment/${analysisId}/success`,
        failUrl: `${window.location.origin}/payment/${analysisId}/fail`,
      });
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { error?: { message?: string } } } })
          ?.response?.data?.error?.message ||
        (err as Error)?.message ||
        "결제 처리 중 오류가 발생했습니다.";
      setError(msg);
    }
  };

  return (
    <div className="mx-auto max-w-lg py-8">
      <div className="mb-8 text-center">
        <h1 className="text-2xl font-bold">분석 완료</h1>
        <p className="mt-2 text-gray-500">리포트를 열람하려면 결제가 필요합니다.</p>
      </div>

      {/* Preview Card */}
      {preview && (
        <Card className="mb-6">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <FileText className="h-5 w-5 text-primary-600" />
              분석 결과 미리보기
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            {preview.property_address && (
              <div className="text-sm">
                <span className="text-gray-500">소재지: </span>
                <span className="font-medium">{preview.property_address}</span>
              </div>
            )}
            <div className="text-sm">
              <span className="text-gray-500">예상 낙찰가: </span>
              <span className="font-medium">{formatKRW(preview.preview.expected_winning_bid)}</span>
            </div>
            <div className="text-sm">
              <span className="text-gray-500">권리 분석: </span>
              <span className="font-medium">{preview.preview.total_rights}건</span>
            </div>
            {preview.preview.rights_summary.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {preview.preview.rights_summary.map((s, i) => (
                  <span key={i} className="rounded-full bg-gray-100 px-3 py-1 text-xs text-gray-600">{s}</span>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* Payment Card */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <CreditCard className="h-5 w-5 text-primary-600" />
            결제
          </CardTitle>
          <CardDescription>배당 분석 리포트 1건</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex items-center justify-between rounded-lg bg-gray-50 p-4">
            <span className="text-gray-600">결제 금액</span>
            <span className="text-xl font-bold text-primary-700">{formatKRW(9900)}</span>
          </div>

          <div className="flex items-center gap-2 text-xs text-gray-400">
            <Shield className="h-4 w-4" />
            안전한 Toss 결제로 진행됩니다.
          </div>

          {error && (
            <div className="rounded-lg bg-red-50 p-3 text-sm text-red-600">{error}</div>
          )}

          <Button
            className="w-full"
            size="lg"
            onClick={handlePayment}
            disabled={prepareMutation.isPending || confirmMutation.isPending}
          >
            {prepareMutation.isPending || confirmMutation.isPending ? "처리 중..." : "결제하기"}
          </Button>
        </CardContent>
      </Card>
    </div>
  );
}
