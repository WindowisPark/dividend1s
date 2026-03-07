"use client";

import { UploadForm } from "@/components/upload/UploadForm";

export default function UploadPage() {
  return (
    <div className="py-8">
      <div className="mb-8 text-center">
        <h1 className="text-2xl font-bold">등기부등본 분석</h1>
        <p className="mt-2 text-gray-500">
          PDF를 업로드하고 예상 낙찰가를 입력하면 배당금을 자동 계산합니다.
        </p>
      </div>
      <UploadForm />
    </div>
  );
}
