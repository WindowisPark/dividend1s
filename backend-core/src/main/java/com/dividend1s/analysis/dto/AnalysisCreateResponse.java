package com.dividend1s.analysis.dto;

import com.dividend1s.analysis.entity.AnalysisStatus;

import java.util.UUID;

public record AnalysisCreateResponse(
        UUID analysisId,
        AnalysisStatus status
) {}
