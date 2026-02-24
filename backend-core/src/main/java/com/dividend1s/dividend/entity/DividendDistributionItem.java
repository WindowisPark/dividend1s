package com.dividend1s.dividend.entity;

import com.dividend1s.document.entity.Right;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Generated;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "dividend_distribution_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DividendDistributionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dividend_calculation_id", nullable = false)
    private DividendCalculation dividendCalculation;

    // NULL 가능: 집행비용·세금처럼 rights와 무관한 항목
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "right_id")
    private Right right;

    // item_type 값: docs/03-db-schema.md 의 dividend_distribution_items 주석 참고
    @Column(name = "item_type", nullable = false, length = 50)
    private String itemType;

    @Column(name = "creditor_name", length = 200)
    private String creditorName;

    @Column(name = "priority_rank", nullable = false)
    private Integer priorityRank;

    @Column(name = "claimed_amount")
    private Long claimedAmount;

    @Column(name = "distributed_amount", nullable = false)
    private Long distributedAmount;

    // DB GENERATED ALWAYS AS (claimed - distributed) STORED
    @Generated
    @Column(name = "shortage_amount", insertable = false, updatable = false)
    private Long shortageAmount;

    @Column(name = "distribution_rate", precision = 10, scale = 4)
    private BigDecimal distributionRate;

    @Column(name = "is_target", nullable = false)
    @Builder.Default
    private boolean isTarget = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;
}
