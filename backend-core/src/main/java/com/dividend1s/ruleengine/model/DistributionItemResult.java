package com.dividend1s.ruleengine.model;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * 채권자별 배당 결과 DTO.
 * DividendDistributionItem 엔티티로 변환하여 저장.
 */
@Getter
@Builder
public class DistributionItemResult {

    private final UUID rightId;           // null: 집행비용/세금 등 rights와 무관한 항목
    private final String itemType;        // execution_cost, national_tax, mortgage 등
    private final String creditorName;
    private final int priorityRank;
    private final long claimedAmount;
    private final long distributedAmount;
    private final BigDecimal distributionRate;
    private final boolean isTarget;
    private final String notes;
    private final int sortOrder;
}
