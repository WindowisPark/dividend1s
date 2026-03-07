"use client";

import { CheckCircle2, Loader2, AlertCircle, FileSearch, Calculator } from "lucide-react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ANALYSIS_STATUS_LABELS } from "@/lib/constants";
import type { AnalysisStatus } from "@/types";

interface Props {
  status: AnalysisStatus;
  progress: number;
}

const STATUS_STEPS = [
  { key: "parsing", label: "문서 분석", icon: FileSearch },
  { key: "calculating", label: "배당 계산", icon: Calculator },
  { key: "completed", label: "완료", icon: CheckCircle2 },
] as const;

function stepState(step: string, current: AnalysisStatus) {
  const order = ["pending", "parsing", "calculating", "completed"];
  const stepIdx = order.indexOf(step);
  const currentIdx = order.indexOf(current);
  if (current === "failed") return "error";
  if (currentIdx > stepIdx) return "done";
  if (currentIdx === stepIdx) return "active";
  return "pending";
}

export function AnalysisStatusCard({ status, progress }: Props) {
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          {status === "failed" ? (
            <AlertCircle className="h-5 w-5 text-red-500" />
          ) : status === "completed" ? (
            <CheckCircle2 className="h-5 w-5 text-green-500" />
          ) : (
            <Loader2 className="h-5 w-5 animate-spin text-primary-600" />
          )}
          {ANALYSIS_STATUS_LABELS[status] || status}
        </CardTitle>
      </CardHeader>
      <CardContent>
        {/* Progress bar */}
        <div className="mb-6 h-2 w-full overflow-hidden rounded-full bg-gray-100">
          <div
            className={`h-full rounded-full transition-all duration-500 ${
              status === "failed" ? "bg-red-500" : "bg-primary-600"
            }`}
            style={{ width: `${progress}%` }}
          />
        </div>

        {/* Step indicators */}
        <div className="flex justify-between">
          {STATUS_STEPS.map(({ key, label, icon: Icon }) => {
            const state = stepState(key, status);
            return (
              <div key={key} className="flex flex-col items-center gap-1">
                <div
                  className={`flex h-10 w-10 items-center justify-center rounded-full ${
                    state === "done" ? "bg-green-100 text-green-600" :
                    state === "active" ? "bg-primary-100 text-primary-600" :
                    state === "error" ? "bg-red-100 text-red-500" :
                    "bg-gray-100 text-gray-400"
                  }`}
                >
                  <Icon className="h-5 w-5" />
                </div>
                <span className={`text-xs ${
                  state === "active" ? "font-medium text-primary-600" :
                  state === "done" ? "text-green-600" :
                  "text-gray-400"
                }`}>
                  {label}
                </span>
              </div>
            );
          })}
        </div>
      </CardContent>
    </Card>
  );
}
