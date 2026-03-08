package com.dividend1s.report.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ReportResponse(
        UUID analysisId,
        PropertyInfo property,
        List<RightResponse> rights,
        DividendCalculationResponse dividendCalculation
) {
    public record PropertyInfo(
            String address,
            Map<String, Object> details
    ) {}

    public record RightResponse(
            String sectionType,
            String registrationNumber,
            String receiptDate,
            String rightType,
            String rightTypeLabel,
            String creditorName,
            Long maxClaimAmount,
            Long principalAmount,
            boolean isCancelled,
            Integer confidenceScore,
            String parsingMethod
    ) {}

    public record DividendCalculationResponse(
            long expectedWinningBid,
            long totalDistributable,
            long totalDistributed,
            long remainingAfterDist,
            List<DividendDistributionItemResponse> distributionItems,
            Long targetExpectedDividend,
            BigDecimal targetReturnRate
    ) {}
}
