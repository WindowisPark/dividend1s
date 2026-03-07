package com.dividend1s.analysis.dto;

import java.util.List;
import java.util.UUID;

public record AnalysisResultResponse(
        UUID analysisId,
        String propertyAddress,
        int rightsCount,
        boolean isPaymentRequired,
        Long expectedWinningBid,
        int totalRights,
        List<String> rightsSummary
) {}
