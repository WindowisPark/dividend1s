package com.dividend1s.payment.service;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.repository.AnalysisRequestRepository;
import com.dividend1s.auth.entity.User;
import com.dividend1s.auth.repository.UserRepository;
import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import com.dividend1s.payment.dto.PaymentConfirmRequest;
import com.dividend1s.payment.dto.PaymentPrepareRequest;
import com.dividend1s.payment.dto.PaymentPrepareResponse;
import com.dividend1s.payment.entity.Payment;
import com.dividend1s.payment.entity.PaymentStatus;
import com.dividend1s.payment.repository.PaymentRepository;
import com.dividend1s.report.entity.Report;
import com.dividend1s.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private static final int REPORT_PRICE = 9_900;
    private static final String ORDER_NAME = "배당1초 분석 리포트";

    private final PaymentRepository paymentRepository;
    private final AnalysisRequestRepository analysisRequestRepository;
    private final UserRepository userRepository;
    private final ReportRepository reportRepository;

    @Transactional
    public PaymentPrepareResponse prepare(UUID userId, PaymentPrepareRequest request) {
        AnalysisRequest analysisRequest = analysisRequestRepository
                .findByIdAndUserId(request.analysisId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ANALYSIS_NOT_FOUND));

        if (!analysisRequest.isCompleted()) {
            throw new BusinessException(ErrorCode.ANALYSIS_NOT_COMPLETED);
        }

        if (paymentRepository.existsByAnalysisRequestIdAndStatus(analysisRequest.getId(), PaymentStatus.COMPLETED)) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_COMPLETED);
        }

        User user = userRepository.getReferenceById(userId);
        String orderId = generateOrderId();

        Payment payment = Payment.builder()
                .user(user)
                .analysisRequest(analysisRequest)
                .paymentProvider(request.paymentProvider())
                .orderId(orderId)
                .amount(REPORT_PRICE)
                .build();

        paymentRepository.save(payment);

        return new PaymentPrepareResponse(orderId, REPORT_PRICE, ORDER_NAME);
    }

    @Transactional
    public void confirm(PaymentConfirmRequest request) {
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        if (payment.getAmount() != request.amount()) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        // TODO: Toss Payments API 서버 측 검증 호출
        // tossPaymentClient.confirm(request.paymentKey(), request.orderId(), request.amount());

        payment.complete(request.paymentKey(), null);

        // Paywall 해제: reports.is_accessible = true
        reportRepository.findByAnalysisRequestId(payment.getAnalysisRequest().getId())
                .ifPresent(report -> report.unlock(payment));

        log.info("Payment confirmed: orderId={}", request.orderId());
    }

    @Transactional
    public void handleTossWebhook(String rawBody) {
        // TODO: Toss Webhook 시그니처 검증 후 결제 상태 동기화
        log.info("Toss webhook received");
    }

    private String generateOrderId() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "DIV1S-" + timestamp + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
