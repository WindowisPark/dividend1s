import { useState, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import api from "@/lib/api";
import { API_URL } from "@/lib/constants";
import type { ApiResponse, AnalysisStatusData, AnalysisStatus, SseStatusEvent } from "@/types";

export function useAnalysisStatus(analysisId: string) {
  const [sseStatus, setSseStatus] = useState<AnalysisStatus | null>(null);
  const [sseProgress, setSseProgress] = useState(0);
  const [sseConnected, setSseConnected] = useState(false);

  // SSE connection
  useEffect(() => {
    if (!analysisId) return;

    const token = typeof window !== "undefined" ? localStorage.getItem("access_token") : null;
    // SSE doesn't support custom headers, so pass token as query param
    const url = `${API_URL}/api/v1/analyses/${analysisId}/status/stream${token ? `?token=${token}` : ""}`;
    const eventSource = new EventSource(url);

    eventSource.addEventListener("status", (event) => {
      try {
        const data: SseStatusEvent = JSON.parse(event.data);
        setSseStatus(data.status);
        setSseProgress(data.progress);
        if (data.status === "completed" || data.status === "failed") {
          eventSource.close();
        }
      } catch { /* ignore parse errors */ }
    });

    eventSource.onopen = () => setSseConnected(true);
    eventSource.onerror = () => {
      setSseConnected(false);
      eventSource.close();
    };

    return () => eventSource.close();
  }, [analysisId]);

  // Polling fallback
  const { data: pollData } = useQuery({
    queryKey: ["analysis-status", analysisId],
    queryFn: async () => {
      const { data } = await api.get<ApiResponse<AnalysisStatusData>>(
        `/api/v1/analyses/${analysisId}`
      );
      return data.data!;
    },
    refetchInterval: sseConnected ? false : 3000,
    enabled: !!analysisId,
  });

  const status = sseStatus ?? pollData?.status ?? "pending";
  const progress = sseProgress || (
    status === "pending" ? 0 :
    status === "parsing" ? 30 :
    status === "calculating" ? 70 :
    status === "completed" ? 100 : 0
  );

  return { status, progress, pollData };
}
