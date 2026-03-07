"use client";

import { useEffect } from "react";
import { useRouter, useParams } from "next/navigation";
import { AnalysisStatusCard } from "@/components/analysis/AnalysisStatusCard";
import { useAnalysisStatus } from "@/hooks/useAnalysisStatus";
import { Button } from "@/components/ui/button";
import Link from "next/link";

export default function AnalysisPage() {
  const params = useParams();
  const router = useRouter();
  const analysisId = params.id as string;
  const { status, progress } = useAnalysisStatus(analysisId);

  useEffect(() => {
    if (status === "completed") {
      const timer = setTimeout(() => {
        router.push(`/payment/${analysisId}`);
      }, 1500);
      return () => clearTimeout(timer);
    }
  }, [status, analysisId, router]);

  return (
    <div className="mx-auto max-w-lg py-12">
      <div className="mb-8 text-center">
        <h1 className="text-2xl font-bold">분석 진행 중</h1>
        <p className="mt-2 text-gray-500">
          등기부등본을 분석하고 배당금을 계산하고 있습니다.
        </p>
      </div>

      <AnalysisStatusCard status={status} progress={progress} />

      {status === "completed" && (
        <div className="mt-6 text-center">
          <p className="mb-3 text-sm text-gray-500">분석이 완료되었습니다. 결제 페이지로 이동합니다...</p>
          <Link href={`/payment/${analysisId}`}>
            <Button>결과 확인하기</Button>
          </Link>
        </div>
      )}

      {status === "failed" && (
        <div className="mt-6 text-center">
          <p className="mb-3 text-sm text-red-500">분석 중 오류가 발생했습니다.</p>
          <Link href="/upload">
            <Button variant="outline">다시 시도</Button>
          </Link>
        </div>
      )}
    </div>
  );
}
