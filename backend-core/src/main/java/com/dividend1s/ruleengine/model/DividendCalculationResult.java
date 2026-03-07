package com.dividend1s.ruleengine.model;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Rule Engine 계산 전체 결과.
 * DividendCalculation + DividendDistributionItem 엔티티로 변환하여 저장.
 */
@Getter
@Builder
public class DividendCalculationResult {

    private final long expectedWinningBid;
    private final long auctionExecutionCost;
    private final long nationalTaxAmount;
    private final long localTaxAmount;

    private final long totalDistributable;
    private final long totalDistributed;
    private final long remainingAfterDist;

    private final List<DistributionItemResult> distributionItems;

    // 법령 파라미터 (JSONB 저장용)
    private final Map<String, Object> calculationParams;
}
