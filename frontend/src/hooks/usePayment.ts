import { useMutation } from "@tanstack/react-query";
import api from "@/lib/api";
import type { ApiResponse, PaymentPrepareData, PaymentConfirmRequest } from "@/types";

export function usePaymentPrepare() {
  return useMutation({
    mutationFn: async (params: { analysisId: string; paymentProvider: "toss" }) => {
      const { data } = await api.post<ApiResponse<PaymentPrepareData>>(
        "/api/v1/payments/prepare",
        { analysis_id: params.analysisId, payment_provider: params.paymentProvider }
      );
      return data.data!;
    },
  });
}

export function usePaymentConfirm() {
  return useMutation({
    mutationFn: async (params: PaymentConfirmRequest) => {
      const { data } = await api.post<ApiResponse<{ payment_id: string; status: string }>>(
        "/api/v1/payments/confirm",
        params
      );
      return data.data!;
    },
  });
}
