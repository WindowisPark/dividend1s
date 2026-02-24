package com.dividend1s.payment.entity;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.auth.entity.User;
import com.dividend1s.common.entity.BaseEntity;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_request_id", nullable = false)
    private AnalysisRequest analysisRequest;

    @Column(name = "payment_provider", nullable = false, length = 20)
    private String paymentProvider;   // 'toss' | 'portone'

    @Column(name = "order_id", nullable = false, unique = true, length = 200)
    private String orderId;

    @Column(name = "payment_key", length = 200)
    private String paymentKey;        // Toss paymentKey

    @Column(name = "imp_uid", length = 200)
    private String impUid;            // PortOne imp_uid

    @Column(nullable = false)
    private Integer amount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "KRW";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "failed_reason", columnDefinition = "TEXT")
    private String failedReason;

    @Column(name = "paid_at")
    private OffsetDateTime paidAt;

    // 결제사 원본 응답 — 민감 정보(카드번호 등) 저장 금지
    @Type(JsonType.class)
    @Column(name = "raw_response", columnDefinition = "jsonb")
    private Map<String, Object> rawResponse;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public void complete(String paymentKey, Map<String, Object> rawResponse) {
        this.paymentKey = paymentKey;
        this.status = PaymentStatus.COMPLETED;
        this.paidAt = OffsetDateTime.now();
        this.rawResponse = rawResponse;
    }

    public void fail(String reason) {
        this.status = PaymentStatus.FAILED;
        this.failedReason = reason;
    }

    public boolean isCompleted() {
        return this.status == PaymentStatus.COMPLETED;
    }
}
