package com.dividend1s.payment.repository;

import com.dividend1s.payment.entity.Payment;
import com.dividend1s.payment.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByOrderId(String orderId);

    Optional<Payment> findByAnalysisRequestIdAndStatus(UUID analysisRequestId, PaymentStatus status);

    boolean existsByAnalysisRequestIdAndStatus(UUID analysisRequestId, PaymentStatus status);
}
