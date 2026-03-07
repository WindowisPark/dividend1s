package com.dividend1s.ruleengine.model;

import lombok.Builder;
import lombok.Getter;

/**
 * Rule Engine 입력 파라미터 래퍼.
 * 사용자 입력(당해세, 소액임차인) + 법령 파라미터를 포함.
 */
@Getter
@Builder
public class CalculationParams {

    private final long expectedWinningBid;

    // 사용자 입력 (미입력 시 0)
    @Builder.Default
    private final long nationalTaxAmount = 0;
    @Builder.Default
    private final long localTaxAmount = 0;
    @Builder.Default
    private final int smallTenantCount = 0;

    // 지역별 소액임차인 기준 (SmallTenantRegulationTable에서 조회)
    @Builder.Default
    private final long smallTenantThreshold = 0;
    @Builder.Default
    private final long smallTenantMaxDividend = 0;

    // 경매집행비용 비율 (낙찰가 대비)
    @Builder.Default
    private final double executionCostRate = 0.006;

    // 지역 코드 (서울, 수도권, 광역시, 기타)
    @Builder.Default
    private final String region = "unknown";
}
