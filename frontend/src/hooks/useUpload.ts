import { useMutation } from "@tanstack/react-query";
import api from "@/lib/api";
import type { ApiResponse, AnalysisCreateData } from "@/types";

interface UploadParams {
  file: File;
  expectedWinningBid: number;
  propertyType?: string;
  nationalTaxAmount?: number;
  localTaxAmount?: number;
  smallTenantCount?: number;
}

export function useUpload() {
  return useMutation({
    mutationFn: async (params: UploadParams) => {
      const formData = new FormData();
      formData.append("file", params.file);
      formData.append("expected_winning_bid", params.expectedWinningBid.toString());
      if (params.propertyType) formData.append("property_type", params.propertyType);
      if (params.nationalTaxAmount) formData.append("national_tax_amount", params.nationalTaxAmount.toString());
      if (params.localTaxAmount) formData.append("local_tax_amount", params.localTaxAmount.toString());
      if (params.smallTenantCount) formData.append("small_tenant_count", params.smallTenantCount.toString());

      const { data } = await api.post<ApiResponse<AnalysisCreateData>>(
        "/api/v1/analyses",
        formData,
        { headers: { "Content-Type": "multipart/form-data" } }
      );
      return data.data!;
    },
  });
}
