package com.dividend1s.payment.controller;

import com.dividend1s.common.response.ApiResponse;
import com.dividend1s.payment.dto.PaymentConfirmRequest;
import com.dividend1s.payment.dto.PaymentPrepareRequest;
import com.dividend1s.payment.dto.PaymentPrepareResponse;
import com.dividend1s.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Payment", description = "결제 API")
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "결제 준비 (주문번호 생성)")
    @PostMapping("/prepare")
    public ApiResponse<PaymentPrepareResponse> prepare(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody PaymentPrepareRequest request
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        return ApiResponse.ok(paymentService.prepare(userId, request));
    }

    @Operation(summary = "결제 확인 (Toss 결제 성공 후 프론트 호출)")
    @PostMapping("/confirm")
    public ApiResponse<Map<String, Object>> confirm(
            @Valid @RequestBody PaymentConfirmRequest request
    ) {
        return ApiResponse.ok(paymentService.confirm(request));
    }

    @Operation(summary = "Toss Payments Webhook 수신", description = "Toss가 직접 호출하는 엔드포인트 - JWT 인증 불필요")
    @PostMapping("/webhook/toss")
    public ApiResponse<Void> tossWebhook(@RequestBody String rawBody) {
        paymentService.handleTossWebhook(rawBody);
        return ApiResponse.ok();
    }
}
