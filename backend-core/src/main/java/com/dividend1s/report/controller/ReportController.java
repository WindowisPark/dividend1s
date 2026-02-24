package com.dividend1s.report.controller;

import com.dividend1s.common.response.ApiResponse;
import com.dividend1s.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Report", description = "리포트 API")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "리포트 전체 조회 (결제 완료 후 접근 가능)")
    @GetMapping("/{analysisId}")
    public ApiResponse<?> getReport(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable UUID analysisId
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        reportService.recordAccess(analysisId);
        // TODO: dividend_calculations + distribution_items 포함한 전체 리포트 데이터 반환
        return ApiResponse.ok(null);
    }

    @Operation(summary = "리포트 PDF 다운로드 URL 발급 (Signed URL, 10분 유효)")
    @GetMapping("/{analysisId}/download")
    public ApiResponse<Map<String, String>> getDownloadUrl(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable UUID analysisId
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        String downloadUrl = reportService.generateDownloadUrl(analysisId, userId);
        return ApiResponse.ok(Map.of("download_url", downloadUrl));
    }
}
