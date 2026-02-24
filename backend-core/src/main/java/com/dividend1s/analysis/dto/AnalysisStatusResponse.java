package com.dividend1s.analysis.dto;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.entity.AnalysisStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AnalysisStatusResponse(
        UUID analysisId,
        AnalysisStatus status,
        String propertyAddress,
        Long expectedWinningBid,
        OffsetDateTime createdAt
) {
    public static AnalysisStatusResponse from(AnalysisRequest request) {
        return new AnalysisStatusResponse(
                request.getId(),
                request.getStatus(),
                request.getPropertyAddress(),
                request.getExpectedWinningBid(),
                request.getCreatedAt()
        );
    }
}
