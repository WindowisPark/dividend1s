package com.dividend1s.report.service;

import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import com.dividend1s.common.service.SupabaseStorageService;
import com.dividend1s.document.entity.ParsedRegistry;
import com.dividend1s.document.entity.Right;
import com.dividend1s.document.repository.DocumentRepository;
import com.dividend1s.document.repository.ParsedRegistryRepository;
import com.dividend1s.document.repository.RightRepository;
import com.dividend1s.dividend.entity.DividendCalculation;
import com.dividend1s.dividend.repository.DividendCalculationRepository;
import com.dividend1s.dividend.repository.DividendDistributionItemRepository;
import com.dividend1s.report.dto.DividendDistributionItemResponse;
import com.dividend1s.report.dto.ReportResponse;
import com.dividend1s.report.entity.Report;
import com.dividend1s.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final DividendCalculationRepository dividendCalculationRepository;
    private final DividendDistributionItemRepository distributionItemRepository;
    private final DocumentRepository documentRepository;
    private final ParsedRegistryRepository parsedRegistryRepository;
    private final RightRepository rightRepository;
    private final SupabaseStorageService storageService;

    public ReportResponse getFullReportData(UUID analysisId, UUID userId) {
        Report report = getAccessibleReport(analysisId, userId);
        report.recordAccess();

        // Property info
        var document = documentRepository.findByAnalysisRequestId(analysisId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        var parsedRegistry = parsedRegistryRepository.findByDocumentId(document.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        ReportResponse.PropertyInfo property = new ReportResponse.PropertyInfo(
                parsedRegistry.getPropertyAddress(),
                parsedRegistry.getPropertyDetails()
        );

        // Rights
        List<Right> rights = rightRepository.findByParsedRegistryId(parsedRegistry.getId());
        List<ReportResponse.RightResponse> rightResponses = rights.stream()
                .map(r -> new ReportResponse.RightResponse(
                        r.getSectionType(),
                        r.getRegistrationNumber(),
                        r.getReceiptDate() != null ? r.getReceiptDate().toString() : null,
                        r.getRightType(),
                        r.getRightTypeLabel(),
                        r.getCreditorName(),
                        r.getMaxClaimAmount(),
                        r.getPrincipalAmount(),
                        r.isCancelled(),
                        r.getConfidenceScore(),
                        r.getParsingMethod()
                ))
                .toList();

        // Dividend calculation
        DividendCalculation calc = dividendCalculationRepository.findByAnalysisRequestId(analysisId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        var items = distributionItemRepository
                .findByDividendCalculationIdOrderBySortOrderAsc(calc.getId());
        List<DividendDistributionItemResponse> itemResponses = items.stream()
                .map(DividendDistributionItemResponse::from)
                .toList();

        ReportResponse.DividendCalculationResponse calcResponse =
                new ReportResponse.DividendCalculationResponse(
                        calc.getExpectedWinningBid(),
                        calc.getTotalDistributable(),
                        calc.getTotalDistributed(),
                        calc.getRemainingAfterDist(),
                        itemResponses,
                        calc.getTargetExpectedDividend(),
                        calc.getTargetReturnRate()
                );

        return new ReportResponse(analysisId, property, rightResponses, calcResponse);
    }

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
        Report report = getAccessibleReport(analysisId, userId);
        if (report.getStoragePath() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "PDF 리포트가 아직 생성되지 않았습니다.");
        }
        return storageService.generateSignedUrl(report.getStoragePath(), 600); // 10분
    }
}
