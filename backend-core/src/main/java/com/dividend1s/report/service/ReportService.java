package com.dividend1s.report.service;

import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import com.dividend1s.report.entity.Report;
import com.dividend1s.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;

    public Report getAccessibleReport(UUID analysisId, UUID userId) {
        Report report = reportRepository.findByAnalysisRequestId(analysisId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        if (!report.isAccessible()) {
            throw new BusinessException(ErrorCode.PAYMENT_REQUIRED);
        }

        return report;
    }

    @Transactional
    public Report recordAccess(UUID analysisId) {
        Report report = reportRepository.findByAnalysisRequestIdAndIsAccessibleTrue(analysisId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_REQUIRED));
        report.recordAccess();
        return report;
    }

    public String generateDownloadUrl(UUID analysisId, UUID userId) {
        getAccessibleReport(analysisId, userId);
        // TODO: Supabase Storage Signed URL 생성 (10분 유효)
        return "TODO: signed_url";
    }
}
