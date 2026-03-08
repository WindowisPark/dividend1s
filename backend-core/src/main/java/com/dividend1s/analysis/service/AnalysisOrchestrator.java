package com.dividend1s.analysis.service;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.repository.AnalysisRequestRepository;
import com.dividend1s.common.service.RedisStatusService;
import com.dividend1s.common.service.SupabaseStorageService;
import com.dividend1s.document.entity.Document;
import com.dividend1s.document.entity.ParsedRegistry;
import com.dividend1s.document.entity.Right;
import com.dividend1s.document.repository.DocumentRepository;
import com.dividend1s.document.repository.ParsedRegistryRepository;
import com.dividend1s.document.repository.RightRepository;
import com.dividend1s.dividend.entity.DividendCalculation;
import com.dividend1s.dividend.entity.DividendDistributionItem;
import com.dividend1s.dividend.repository.DividendCalculationRepository;
import com.dividend1s.parsing.client.ParsingServiceClient;
import com.dividend1s.report.entity.Report;
import com.dividend1s.report.repository.ReportRepository;
import com.dividend1s.ruleengine.DividendRuleEngine;
import com.dividend1s.ruleengine.model.CalculationParams;
import com.dividend1s.ruleengine.model.DistributionItemResult;
import com.dividend1s.ruleengine.model.DividendCalculationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * E2E 분석 오케스트레이션.
 * PDF 업로드 → 파싱 → Rule Engine → 리포트 생성.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisOrchestrator {

    private final AnalysisRequestRepository analysisRequestRepository;
    private final DocumentRepository documentRepository;
    private final ParsedRegistryRepository parsedRegistryRepository;
    private final RightRepository rightRepository;
    private final DividendCalculationRepository dividendCalculationRepository;
    private final ReportRepository reportRepository;
    private final SupabaseStorageService storageService;
    private final RedisStatusService redisStatusService;
    private final ParsingServiceClient parsingServiceClient;
    private final DividendRuleEngine ruleEngine;

    @Async("analysisExecutor")
    public void orchestrate(
            UUID analysisId,
            MultipartFile file,
            long nationalTaxAmount,
            long localTaxAmount,
            int smallTenantCount
    ) {
        try {
            doOrchestrate(analysisId, file, nationalTaxAmount, localTaxAmount, smallTenantCount);
        } catch (Exception e) {
            log.error("Analysis orchestration failed: analysisId={}", analysisId, e);
            failAnalysis(analysisId, e.getMessage());
        }
    }

    @Transactional
    public void doOrchestrate(
            UUID analysisId,
            MultipartFile file,
            long nationalTaxAmount,
            long localTaxAmount,
            int smallTenantCount
    ) throws Exception {
        AnalysisRequest request = analysisRequestRepository.findById(analysisId)
                .orElseThrow(() -> new IllegalStateException("AnalysisRequest not found: " + analysisId));

        // ── Step 1: PDF 업로드 ──
        String storagePath = storageService.uploadPdf(
                file.getBytes(), analysisId, file.getOriginalFilename());

        // ── Step 2: Document 레코드 생성 ──
        Document document = Document.builder()
                .analysisRequest(request)
                .fileName(file.getOriginalFilename())
                .storagePath(storagePath)
                .fileSizeBytes((int) file.getSize())
                .build();
        document.startParsing();
        documentRepository.save(document);

        // ── Step 3: 상태 → PARSING ──
        request.startParsing();
        analysisRequestRepository.save(request);
        redisStatusService.updateStatus(analysisId, "parsing", 20);

        // ── Step 4: Parsing Service 호출 ──
        Map<String, Object> parseResult = parsingServiceClient.parse(file, analysisId);

        @SuppressWarnings("unchecked")
        Map<String, Object> parseData = (Map<String, Object>) parseResult.get("data");
        if (parseData == null) {
            throw new RuntimeException("Parsing service returned no data");
        }

        // ── Step 5: ParsedRegistry + Rights 저장 ──
        String rawText = file.getOriginalFilename(); // raw text stored in document
        document.completeParsing(rawText);
        documentRepository.save(document);

        String propertyAddress = (String) parseData.get("property_address");
        @SuppressWarnings("unchecked")
        Map<String, Object> propertyDetails = (Map<String, Object>) parseData.getOrDefault("property_details", Map.of());
        String parserVersion = (String) parseData.getOrDefault("parser_version", "1.0.0");

        ParsedRegistry parsedRegistry = ParsedRegistry.builder()
                .document(document)
                .propertyAddress(propertyAddress)
                .propertyDetails(propertyDetails)
                .sectionARaw(parseData.get("section_a_raw"))
                .sectionBRaw(parseData.get("section_b_raw"))
                .parserVersion(parserVersion)
                .build();
        parsedRegistryRepository.save(parsedRegistry);

        // Rights 저장
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rightsData = (List<Map<String, Object>>) parseData.getOrDefault("rights", List.of());
        List<Right> savedRights = new ArrayList<>();

        for (Map<String, Object> rd : rightsData) {
            Right right = Right.builder()
                    .parsedRegistry(parsedRegistry)
                    .sectionType((String) rd.get("section_type"))
                    .registrationNumber((String) rd.get("registration_number"))
                    .receiptDate(parseDate(rd.get("receipt_date")))
                    .registrationCauseDate(parseDate(rd.get("registration_cause_date")))
                    .registrationCause((String) rd.get("registration_cause"))
                    .rightType((String) rd.get("right_type"))
                    .rightTypeLabel((String) rd.get("right_type_label"))
                    .creditorName((String) rd.get("creditor_name"))
                    .debtorName((String) rd.get("debtor_name"))
                    .maxClaimAmount(toLong(rd.get("max_claim_amount")))
                    .principalAmount(toLong(rd.get("principal_amount")))
                    .isCancelled(Boolean.TRUE.equals(rd.get("is_cancelled")))
                    .cancelCause((String) rd.get("cancel_cause"))
                    .confidenceScore(toInt(rd.get("confidence_score")))
                    .parsingMethod((String) rd.getOrDefault("parsing_method", "regex"))
                    .sortOrder(toInt(rd.get("sort_order")))
                    .rawData(rd)
                    .build();
            savedRights.add(rightRepository.save(right));
        }

        // 부동산 정보 업데이트
        if (propertyAddress != null) {
            request.updatePropertyInfo(propertyAddress, request.getPropertyType());
            analysisRequestRepository.save(request);
        }

        redisStatusService.updateStatus(analysisId, "parsing", 50);

        // ── Step 6: 상태 → CALCULATING ──
        request.startCalculating();
        analysisRequestRepository.save(request);
        redisStatusService.updateStatus(analysisId, "calculating", 60);

        // ── Step 7: Rule Engine 실행 ──
        List<Right> activeRights = savedRights.stream()
                .filter(r -> !r.isCancelled())
                .toList();

        CalculationParams calcParams = CalculationParams.builder()
                .expectedWinningBid(request.getExpectedWinningBid())
                .nationalTaxAmount(nationalTaxAmount)
                .localTaxAmount(localTaxAmount)
                .smallTenantCount(smallTenantCount)
                .build();

        DividendCalculationResult calcResult = ruleEngine.calculate(activeRights, calcParams);

        redisStatusService.updateStatus(analysisId, "calculating", 80);

        // ── Step 8: DividendCalculation + Items 저장 ──
        DividendCalculation calculation = DividendCalculation.builder()
                .analysisRequest(request)
                .expectedWinningBid(calcResult.getExpectedWinningBid())
                .auctionExecutionCost(calcResult.getAuctionExecutionCost())
                .nationalTaxAmount(calcResult.getNationalTaxAmount())
                .localTaxAmount(calcResult.getLocalTaxAmount())
                .totalDistributable(calcResult.getTotalDistributable())
                .totalDistributed(calcResult.getTotalDistributed())
                .remainingAfterDist(calcResult.getRemainingAfterDist())
                .calculationParams(calcResult.getCalculationParams())
                .ruleEngineVersion(DividendRuleEngine.VERSION)
                .build();
        dividendCalculationRepository.save(calculation);

        for (DistributionItemResult item : calcResult.getDistributionItems()) {
            Right rightRef = item.getRightId() != null
                    ? rightRepository.getReferenceById(item.getRightId())
                    : null;

            DividendDistributionItem distItem = DividendDistributionItem.builder()
                    .dividendCalculation(calculation)
                    .right(rightRef)
                    .itemType(item.getItemType())
                    .creditorName(item.getCreditorName())
                    .priorityRank(item.getPriorityRank())
                    .claimedAmount(item.getClaimedAmount())
                    .distributedAmount(item.getDistributedAmount())
                    .distributionRate(item.getDistributionRate())
                    .isTarget(item.isTarget())
                    .notes(item.getNotes())
                    .sortOrder(item.getSortOrder())
                    .build();
            calculation.getDistributionItems().add(distItem);
        }
        dividendCalculationRepository.save(calculation);

        // ── Step 9: Report 레코드 생성 (is_accessible=false) ──
        Report report = Report.builder()
                .analysisRequest(request)
                .reportVersion("1.0")
                .build();
        reportRepository.save(report);

        // ── Step 10: 상태 → COMPLETED ──
        request.complete();
        analysisRequestRepository.save(request);
        redisStatusService.updateStatus(analysisId, "completed", 100);

        log.info("Analysis completed: analysisId={}", analysisId);
    }

    @Transactional
    public void failAnalysis(UUID analysisId, String errorMessage) {
        analysisRequestRepository.findById(analysisId).ifPresent(request -> {
            request.fail(errorMessage);
            analysisRequestRepository.save(request);
        });
        redisStatusService.updateStatus(analysisId, "failed", 0);
    }

    // ── 유틸리티 ──

    private LocalDate parseDate(Object obj) {
        if (obj == null) return null;
        if (obj instanceof LocalDate ld) return ld;
        try {
            return LocalDate.parse(obj.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private Long toLong(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(obj.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer toInt(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(obj.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
