"use client";

import { useState, useCallback } from "react";
import { useRouter } from "next/navigation";
import { Upload, FileText, X, ChevronDown, ChevronUp } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { useUpload } from "@/hooks/useUpload";
import { PROPERTY_TYPES, MAX_FILE_SIZE_BYTES, MAX_FILE_SIZE_MB } from "@/lib/constants";
import { formatNumber } from "@/lib/utils";

export function UploadForm() {
  const router = useRouter();
  const upload = useUpload();

  const [file, setFile] = useState<File | null>(null);
  const [expectedWinningBid, setExpectedWinningBid] = useState("");
  const [propertyType, setPropertyType] = useState("");
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [nationalTax, setNationalTax] = useState("");
  const [localTax, setLocalTax] = useState("");
  const [smallTenantCount, setSmallTenantCount] = useState("");
  const [dragOver, setDragOver] = useState(false);
  const [fileError, setFileError] = useState("");

  const validateFile = (f: File): boolean => {
    if (f.type !== "application/pdf") {
      setFileError("PDF 파일만 업로드 가능합니다.");
      return false;
    }
    if (f.size > MAX_FILE_SIZE_BYTES) {
      setFileError(`파일 크기는 ${MAX_FILE_SIZE_MB}MB를 초과할 수 없습니다.`);
      return false;
    }
    setFileError("");
    return true;
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    if (f && validateFile(f)) setFile(f);
  };

  const handleDrop = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    const f = e.dataTransfer.files[0];
    if (f && validateFile(f)) setFile(f);
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!file || !expectedWinningBid) return;

    const result = await upload.mutateAsync({
      file,
      expectedWinningBid: Number(expectedWinningBid.replace(/,/g, "")),
      propertyType: propertyType || undefined,
      nationalTaxAmount: nationalTax ? Number(nationalTax.replace(/,/g, "")) : undefined,
      localTaxAmount: localTax ? Number(localTax.replace(/,/g, "")) : undefined,
      smallTenantCount: smallTenantCount ? Number(smallTenantCount) : undefined,
    });

    router.push(`/analysis/${result.analysis_id}`);
  };

  const handleBidChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const raw = e.target.value.replace(/[^0-9]/g, "");
    setExpectedWinningBid(raw ? formatNumber(Number(raw)) : "");
  };

  const handleTaxChange = (setter: (v: string) => void) => (e: React.ChangeEvent<HTMLInputElement>) => {
    const raw = e.target.value.replace(/[^0-9]/g, "");
    setter(raw ? formatNumber(Number(raw)) : "");
  };

  return (
    <Card className="mx-auto max-w-lg">
      <CardHeader>
        <CardTitle>등기부등본 분석</CardTitle>
      </CardHeader>
      <form onSubmit={handleSubmit}>
        <CardContent className="space-y-6">
          {/* PDF Upload */}
          <div className="space-y-2">
            <Label>등기부등본 PDF</Label>
            <div
              className={`flex flex-col items-center justify-center rounded-lg border-2 border-dashed p-8 transition-colors ${
                dragOver ? "border-primary-500 bg-primary-50" : "border-gray-300"
              }`}
              onDragOver={(e) => { e.preventDefault(); setDragOver(true); }}
              onDragLeave={() => setDragOver(false)}
              onDrop={handleDrop}
            >
              {file ? (
                <div className="flex items-center gap-2">
                  <FileText className="h-5 w-5 text-primary-600" />
                  <span className="text-sm font-medium">{file.name}</span>
                  <button type="button" onClick={() => setFile(null)}>
                    <X className="h-4 w-4 text-gray-400 hover:text-gray-600" />
                  </button>
                </div>
              ) : (
                <>
                  <Upload className="mb-2 h-8 w-8 text-gray-400" />
                  <p className="text-sm text-gray-500">
                    PDF 파일을 드래그하거나{" "}
                    <label className="cursor-pointer text-primary-600 hover:underline">
                      파일 선택
                      <input type="file" accept=".pdf" className="hidden" onChange={handleFileChange} />
                    </label>
                  </p>
                  <p className="mt-1 text-xs text-gray-400">최대 {MAX_FILE_SIZE_MB}MB</p>
                </>
              )}
            </div>
            {fileError && <p className="text-sm text-red-500">{fileError}</p>}
          </div>

          {/* Expected Winning Bid */}
          <div className="space-y-2">
            <Label htmlFor="bid">예상 낙찰가 (원)</Label>
            <Input
              id="bid"
              placeholder="500,000,000"
              value={expectedWinningBid}
              onChange={handleBidChange}
              required
            />
          </div>

          {/* Property Type */}
          <div className="space-y-2">
            <Label htmlFor="type">부동산 유형 (선택)</Label>
            <select
              id="type"
              className="flex h-10 w-full rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-primary-500"
              value={propertyType}
              onChange={(e) => setPropertyType(e.target.value)}
            >
              <option value="">선택하세요</option>
              {PROPERTY_TYPES.map((t) => (
                <option key={t.value} value={t.value}>{t.label}</option>
              ))}
            </select>
          </div>

          {/* Advanced: Tax + Small Tenant */}
          <div>
            <button
              type="button"
              className="flex items-center gap-1 text-sm text-gray-500 hover:text-gray-700"
              onClick={() => setShowAdvanced(!showAdvanced)}
            >
              {showAdvanced ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
              당해세 / 소액임차인 입력 (선택)
            </button>
            {showAdvanced && (
              <div className="mt-3 space-y-3 rounded-lg bg-gray-50 p-4">
                <div className="space-y-1">
                  <Label htmlFor="nationalTax" className="text-xs">국세 당해세 (원)</Label>
                  <Input id="nationalTax" placeholder="0" value={nationalTax} onChange={handleTaxChange(setNationalTax)} />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="localTax" className="text-xs">지방세 당해세 (원)</Label>
                  <Input id="localTax" placeholder="0" value={localTax} onChange={handleTaxChange(setLocalTax)} />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="tenants" className="text-xs">소액임차인 수</Label>
                  <Input id="tenants" type="number" min="0" placeholder="0" value={smallTenantCount} onChange={(e) => setSmallTenantCount(e.target.value)} />
                </div>
                <p className="text-xs text-gray-400">미입력 시 0원으로 계산됩니다.</p>
              </div>
            )}
          </div>

          {/* Submit */}
          {upload.error && (
            <div className="rounded-lg bg-red-50 p-3 text-sm text-red-600">
              분석 요청에 실패했습니다. 다시 시도해주세요.
            </div>
          )}
          <Button
            type="submit"
            className="w-full"
            size="lg"
            disabled={!file || !expectedWinningBid || upload.isPending}
          >
            {upload.isPending ? "분석 요청 중..." : "분석 시작"}
          </Button>
        </CardContent>
      </form>
    </Card>
  );
}
