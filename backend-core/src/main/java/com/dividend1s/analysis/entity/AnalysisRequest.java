package com.dividend1s.analysis.entity;

import com.dividend1s.auth.entity.User;
import com.dividend1s.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "analysis_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AnalysisRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "property_address", columnDefinition = "TEXT")
    private String propertyAddress;

    @Column(name = "property_type", length = 50)
    private String propertyType;

    @Column(name = "expected_winning_bid", nullable = false)
    private Long expectedWinningBid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AnalysisStatus status = AnalysisStatus.PENDING;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    // 상태 전환 메서드
    public void startParsing() {
        this.status = AnalysisStatus.PARSING;
    }

    public void startCalculating() {
        this.status = AnalysisStatus.CALCULATING;
    }

    public void complete() {
        this.status = AnalysisStatus.COMPLETED;
    }

    public void fail(String errorMessage) {
        this.status = AnalysisStatus.FAILED;
        this.errorMessage = errorMessage;
    }

    public boolean isCompleted() {
        return this.status == AnalysisStatus.COMPLETED;
    }

    public void updatePropertyInfo(String address, String type) {
        this.propertyAddress = address;
        this.propertyType = type;
    }
}
