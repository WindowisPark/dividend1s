package com.dividend1s.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PaymentPrepareRequest(
        @NotNull UUID analysisId,
        @NotBlank String paymentProvider  // 'toss' | 'portone'
) {}
