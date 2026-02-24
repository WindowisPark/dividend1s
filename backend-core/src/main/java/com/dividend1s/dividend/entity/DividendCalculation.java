package com.dividend1s.dividend.entity;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.common.entity.BaseEntity;
import com.dividend1s.document.entity.Right;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "dividend_calculations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DividendCalculation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_request_id", nullable = false, unique = true)
    private AnalysisRequest analysisRequest;

    // 계산 기준값
    @Column(name = "expected_winning_bid", nullable = false)
    private Long expectedWinningBid;

    @Column(name = "auction_execution_cost")
    private Long auctionExecutionCost;

    @Column(name = "national_tax_amount")
    private Long nationalTaxAmount;

    @Column(name = "local_tax_amount")
    private Long localTaxAmount;

    // 분석 대상 채권
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_right_id")
    private Right targetRight;

    @Column(name = "target_purchase_price")
    private Long targetPurchasePrice;

    // 법령 기준 파라미터 (지역별/시점별)
    @Type(JsonType.class)
    @Column(name = "calculation_params", columnDefinition = "jsonb")
    private Map<String, Object> calculationParams;

    // 계산 결과 요약
    @Column(name = "total_distributable", nullable = false)
    private Long totalDistributable;

    @Column(name = "total_distributed")
    private Long totalDistributed;

    @Column(name = "remaining_after_dist")
    private Long remainingAfterDist;

    // 내 채권 예상 수익
    @Column(name = "target_expected_dividend")
    private Long targetExpectedDividend;

    @Column(name = "target_claim_amount")
    private Long targetClaimAmount;

    @Column(name = "target_return_rate", precision = 10, scale = 4)
    private BigDecimal targetReturnRate;

    @Column(name = "rule_engine_version", nullable = false, length = 20)
    private String ruleEngineVersion;

    @Column(name = "calculated_at", nullable = false)
    @Builder.Default
    private OffsetDateTime calculatedAt = OffsetDateTime.now();

    @OneToMany(mappedBy = "dividendCalculation", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DividendDistributionItem> distributionItems = new ArrayList<>();
}
