package com.dividend1s.analysis.controller;

import com.dividend1s.analysis.dto.AnalysisCreateResponse;
import com.dividend1s.analysis.dto.AnalysisResultResponse;
import com.dividend1s.analysis.dto.AnalysisStatusResponse;
import com.dividend1s.analysis.service.AnalysisService;
import com.dividend1s.common.response.ApiResponse;
import com.dividend1s.common.service.RedisStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Tag(name = "Analysis", description = "분석 요청 API")
@RestController
@RequestMapping("/api/v1/analyses")
@RequiredArgsConstructor
public class AnalysisController {

    private final AnalysisService analysisService;
    private final RedisStatusService redisStatusService;

    private final ScheduledExecutorService sseScheduler =
            Executors.newScheduledThreadPool(2);

    @Operation(summary = "분석 요청 생성 + 문서 업로드")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<AnalysisCreateResponse> createAnalysis(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestPart("file") MultipartFile file,
            @RequestParam("expected_winning_bid") Long expectedWinningBid,
            @RequestParam(value = "property_type", required = false) String propertyType,
            @RequestParam(value = "national_tax_amount", required = false) Long nationalTaxAmount,
            @RequestParam(value = "local_tax_amount", required = false) Long localTaxAmount,
            @RequestParam(value = "small_tenant_count", required = false) Integer smallTenantCount
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        return ApiResponse.ok(analysisService.createAnalysis(
                userId, file, expectedWinningBid, propertyType,
                nationalTaxAmount, localTaxAmount, smallTenantCount
        ));
    }

    @Operation(summary = "분석 상태 조회")
    @GetMapping("/{analysisId}")
    public ApiResponse<AnalysisStatusResponse> getStatus(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable UUID analysisId
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        return ApiResponse.ok(analysisService.getStatus(analysisId, userId));
    }

    @Operation(summary = "분석 상태 실시간 구독 (SSE)")
    @GetMapping(value = "/{analysisId}/status/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamStatus(
            @PathVariable UUID analysisId
    ) {
        SseEmitter emitter = new SseEmitter(120_000L);

        sseScheduler.scheduleAtFixedRate(() -> {
            try {
                String statusJson = redisStatusService.getStatus(analysisId);
                if (statusJson != null) {
                    emitter.send(SseEmitter.event()
                            .name("status")
                            .data(statusJson));

                    if (statusJson.contains("\"completed\"") || statusJson.contains("\"failed\"")) {
                        emitter.complete();
                    }
                }
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 2, TimeUnit.SECONDS);

        emitter.onCompletion(() -> {});
        emitter.onTimeout(emitter::complete);

        return emitter;
    }

    @Operation(summary = "분석 결과 미리보기 (결제 전 요약)")
    @GetMapping("/{analysisId}/result")
    public ApiResponse<AnalysisResultResponse> getResult(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable UUID analysisId
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        return ApiResponse.ok(analysisService.getResult(analysisId, userId));
    }
}
