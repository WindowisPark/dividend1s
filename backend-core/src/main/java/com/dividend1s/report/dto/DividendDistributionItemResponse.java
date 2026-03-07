package com.dividend1s.report.dto;

import com.dividend1s.dividend.entity.DividendDistributionItem;

import java.math.BigDecimal;

public record DividendDistributionItemResponse(
        int priorityRank,
        String itemType,
        String creditorName,
        Long claimedAmount,
        long distributedAmount,
        Long shortageAmount,
        BigDecimal distributionRate,
        boolean isTarget,
        String notes
) {
    public static DividendDistributionItemResponse from(DividendDistributionItem item) {
        return new DividendDistributionItemResponse(
                item.getPriorityRank(),
                item.getItemType(),
                item.getCreditorName(),
                item.getClaimedAmount(),
                item.getDistributedAmount(),
                item.getShortageAmount(),
                item.getDistributionRate(),
                item.isTarget(),
                item.getNotes()
        );
    }
}
