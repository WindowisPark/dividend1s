package com.dividend1s.report.entity;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.common.entity.BaseEntity;
import com.dividend1s.payment.entity.Payment;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Report extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_request_id", nullable = false, unique = true)
    private AnalysisRequest analysisRequest;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "storage_path", columnDefinition = "TEXT")
    private String storagePath;

    @Column(name = "file_size_bytes")
    private Integer fileSizeBytes;

    // 결제 완료 후 true로 전환 (Paywall 핵심 플래그)
    @Column(name = "is_accessible", nullable = false)
    @Builder.Default
    private boolean isAccessible = false;

    @Column(name = "first_accessed_at")
    private OffsetDateTime firstAccessedAt;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "report_version", length = 20)
    private String reportVersion;

    @Column(name = "generated_at")
    private OffsetDateTime generatedAt;

    public void unlock(Payment payment) {
        this.isAccessible = true;
        this.payment = payment;
    }

    public void recordAccess() {
        if (this.firstAccessedAt == null) {
            this.firstAccessedAt = OffsetDateTime.now();
        }
    }

    public void setGeneratedFile(String storagePath, Integer fileSizeBytes, String version) {
        this.storagePath = storagePath;
        this.fileSizeBytes = fileSizeBytes;
        this.reportVersion = version;
        this.generatedAt = OffsetDateTime.now();
    }
}
