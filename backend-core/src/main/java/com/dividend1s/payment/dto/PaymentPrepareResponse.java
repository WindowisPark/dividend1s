package com.dividend1s.payment.dto;

public record PaymentPrepareResponse(
        String orderId,
        int amount,
        String orderName
) {}
