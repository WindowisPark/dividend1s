"use client";

import { useParams } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import api from "@/lib/api";
import { formatKRW, formatPercent, formatDate } from "@/lib/utils";
import { ITEM_TYPE_LABELS, RIGHT_TYPE_LABELS, LOW_CONFIDENCE_THRESHOLD } from "@/lib/constants";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Download, TrendingUp, PieChart, AlertTriangle } from "lucide-react";
import type { ApiResponse, ReportData } from "@/types";

export default function ReportPage() {
  const params = useParams();
  const analysisId = params.id as string;

  const { data: report, isLoading, error } = useQuery({
    queryKey: ["report", analysisId],
    queryFn: async () => {
      const { data } = await api.get<ApiResponse<ReportData>>(
        `/api/v1/reports/${analysisId}`
      );
      return data.data!;
    },
    enabled: !!analysisId,
  });

  const handleDownload = async () => {
    try {
      const { data } = await api.get(`/api/v1/reports/${analysisId}/download`);
      if (data.data?.download_url) {
        window.open(data.data.download_url, "_blank");
      }
    } catch {
      alert("PDF 다운로드에 실패했습니다.");
    }
  };

  if (isLoading) {
    return (
      <div className="flex min-h-[40vh] items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-primary-200 border-t-primary-600" />
      </div>
    );
  }

  if (error || !report) {
    return (
      <div className="py-12 text-center text-red-500">
        리포트를 불러올 수 없습니다.
      </div>
    );
  }

  const calc = report.dividend_calculation;

  const hasLlmParsed = report.rights.some(
    (r) => r.parsing_method === "llm_fallback"
  );
  const lowConfidenceRights = report.rights.filter(
    (r) => r.confidence_score != null && r.confidence_score < LOW_CONFIDENCE_THRESHOLD && !r.is_cancelled
  );

  return (
    <div className="space-y-6 py-4">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold">배당 분석 리포트</h1>
          {report.property.address && (
            <p className="mt-1 text-gray-500">{report.property.address}</p>
          )}
        </div>
        <Button variant="outline" onClick={handleDownload}>
          <Download className="mr-2 h-4 w-4" />
          PDF 다운로드
        </Button>
      </div>

      {/* Disclaimer Banner */}
      {(hasLlmParsed || lowConfidenceRights.length > 0) && (
        <div className="flex items-start gap-3 rounded-lg border border-yellow-300 bg-yellow-50 p-4">
          <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-yellow-600" />
          <div className="text-sm text-yellow-800">
            <p className="font-medium">파싱 정보 안내</p>
            <p className="mt-1">
              {hasLlmParsed && "일부 권리 항목이 AI로 파싱되었습니다. "}
              {lowConfidenceRights.length > 0 &&
                `${lowConfidenceRights.length}건의 항목이 낮은 신뢰도로 파싱되었습니다. `}
              등기부등본 원본과 대조하여 확인하시기 바랍니다.
            </p>
          </div>
        </div>
      )}

      {/* Summary Cards */}
      <div className="grid gap-4 md:grid-cols-3">
        <Card>
          <CardContent className="pt-6">
            <p className="text-sm text-gray-500">예상 낙찰가</p>
            <p className="mt-1 text-xl font-bold">{formatKRW(calc.expected_winning_bid)}</p>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="pt-6">
            <p className="text-sm text-gray-500">총 배당금</p>
            <p className="mt-1 text-xl font-bold">{formatKRW(calc.total_distributed)}</p>
          </CardContent>
        </Card>
        <Card className={calc.target_return_rate != null ? "border-primary-200 bg-primary-50" : ""}>
          <CardContent className="pt-6">
            <div className="flex items-center gap-1">
              <TrendingUp className="h-4 w-4 text-primary-600" />
              <p className="text-sm text-gray-500">예상 수익률</p>
            </div>
            <p className="mt-1 text-xl font-bold text-primary-700">
              {formatPercent(calc.target_return_rate)}
            </p>
          </CardContent>
        </Card>
      </div>

      {/* Rights Table */}
      <Card>
        <CardHeader>
          <CardTitle className="text-base">권리 분석 ({report.rights.length}건)</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-gray-500">
                  <th className="pb-2 pr-4">구분</th>
                  <th className="pb-2 pr-4">권리유형</th>
                  <th className="pb-2 pr-4">접수일</th>
                  <th className="pb-2 pr-4">채권자</th>
                  <th className="pb-2 pr-4 text-right">금액</th>
                  <th className="pb-2 pr-4">상태</th>
                  <th className="pb-2">신뢰도</th>
                </tr>
              </thead>
              <tbody>
                {report.rights.map((r, i) => {
                  const isLowConfidence = r.confidence_score != null && r.confidence_score < LOW_CONFIDENCE_THRESHOLD;
                  const isLlm = r.parsing_method === "llm_fallback";
                  return (
                    <tr
                      key={i}
                      className={`border-b last:border-0 ${r.is_cancelled ? "text-gray-400 line-through" : ""} ${isLowConfidence && !r.is_cancelled ? "bg-yellow-50" : ""}`}
                    >
                      <td className="py-2 pr-4">{r.section_type === "A" ? "갑구" : "을구"}</td>
                      <td className="py-2 pr-4">
                        <span>{r.right_type_label || RIGHT_TYPE_LABELS[r.right_type] || r.right_type}</span>
                        {isLlm && (
                          <span className="ml-1.5 inline-flex items-center rounded bg-blue-100 px-1.5 py-0.5 text-xs text-blue-700">
                            AI
                          </span>
                        )}
                      </td>
                      <td className="py-2 pr-4">{r.receipt_date ? formatDate(r.receipt_date) : "-"}</td>
                      <td className="py-2 pr-4">{r.creditor_name || "-"}</td>
                      <td className="py-2 pr-4 text-right">
                        {r.max_claim_amount ? formatKRW(r.max_claim_amount) : r.principal_amount ? formatKRW(r.principal_amount) : "-"}
                      </td>
                      <td className="py-2 pr-4">{r.is_cancelled ? "말소" : "유효"}</td>
                      <td className="py-2">
                        {r.confidence_score != null ? (
                          <span
                            className={`inline-flex items-center gap-1 text-xs font-medium ${
                              r.confidence_score >= 80
                                ? "text-green-600"
                                : r.confidence_score >= LOW_CONFIDENCE_THRESHOLD
                                  ? "text-yellow-600"
                                  : "text-red-600"
                            }`}
                          >
                            {isLowConfidence && <AlertTriangle className="h-3 w-3" />}
                            {r.confidence_score}%
                          </span>
                        ) : (
                          "-"
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {/* Distribution Table */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <PieChart className="h-5 w-5 text-primary-600" />
            배당 명세
          </CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-gray-500">
                  <th className="pb-2 pr-4">순위</th>
                  <th className="pb-2 pr-4">항목</th>
                  <th className="pb-2 pr-4">채권자</th>
                  <th className="pb-2 pr-4 text-right">청구금액</th>
                  <th className="pb-2 pr-4 text-right">배당금</th>
                  <th className="pb-2 text-right">배당률</th>
                </tr>
              </thead>
              <tbody>
                {calc.distribution_items.map((item, i) => (
                  <tr key={i} className={`border-b last:border-0 ${item.is_target ? "bg-primary-50 font-medium" : ""}`}>
                    <td className="py-2 pr-4">{item.priority_rank}</td>
                    <td className="py-2 pr-4">{ITEM_TYPE_LABELS[item.item_type] || item.item_type}</td>
                    <td className="py-2 pr-4">{item.creditor_name || "-"}</td>
                    <td className="py-2 pr-4 text-right">
                      {item.claimed_amount != null ? formatKRW(item.claimed_amount) : "-"}
                    </td>
                    <td className="py-2 pr-4 text-right font-medium">
                      {formatKRW(item.distributed_amount)}
                    </td>
                    <td className="py-2 text-right">
                      {item.distribution_rate != null ? `${item.distribution_rate.toFixed(1)}%` : "-"}
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr className="border-t-2 font-semibold">
                  <td colSpan={3} className="py-2 pr-4">합계</td>
                  <td className="py-2 pr-4 text-right">{formatKRW(calc.total_distributable)}</td>
                  <td className="py-2 pr-4 text-right">{formatKRW(calc.total_distributed)}</td>
                  <td className="py-2 text-right">
                    {((calc.total_distributed / calc.total_distributable) * 100).toFixed(1)}%
                  </td>
                </tr>
                {calc.remaining_after_dist > 0 && (
                  <tr className="text-gray-500">
                    <td colSpan={4} className="py-2 pr-4">배당 후 잔여금</td>
                    <td className="py-2 pr-4 text-right">{formatKRW(calc.remaining_after_dist)}</td>
                    <td />
                  </tr>
                )}
              </tfoot>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
