package com.dividend1s.analysis.service;

import com.dividend1s.analysis.dto.AnalysisCreateResponse;
import com.dividend1s.analysis.dto.AnalysisResultResponse;
import com.dividend1s.analysis.dto.AnalysisStatusResponse;
import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.repository.AnalysisRequestRepository;
import com.dividend1s.auth.entity.User;
import com.dividend1s.auth.repository.UserRepository;
import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import com.dividend1s.document.entity.Right;
import com.dividend1s.document.repository.RightRepository;
import com.dividend1s.document.repository.ParsedRegistryRepository;
import com.dividend1s.document.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisService {

    private static final long MAX_FILE_BYTES = 20L * 1024 * 1024; // 20MB

    private final AnalysisRequestRepository analysisRequestRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final RightRepository rightRepository;
    private final ParsedRegistryRepository parsedRegistryRepository;
    private final AnalysisOrchestrator analysisOrchestrator;

    @Transactional
    public AnalysisCreateResponse createAnalysis(
            UUID userId,
            MultipartFile file,
            Long expectedWinningBid,
            String propertyType,
            Long nationalTaxAmount,
            Long localTaxAmount,
            Integer smallTenantCount
    ) {
        validatePdfFile(file);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        AnalysisRequest analysisRequest = AnalysisRequest.builder()
                .user(user)
                .expectedWinningBid(expectedWinningBid)
                .propertyType(propertyType)
                .build();

        analysisRequestRepository.save(analysisRequest);
        log.info("Analysis request created: id={}", analysisRequest.getId());

        // 비동기 오케스트레이션 트리거
        analysisOrchestrator.orchestrate(
                analysisRequest.getId(),
                file,
                nationalTaxAmount != null ? nationalTaxAmount : 0,
                localTaxAmount != null ? localTaxAmount : 0,
                smallTenantCount != null ? smallTenantCount : 0
        );

        return new AnalysisCreateResponse(analysisRequest.getId(), analysisRequest.getStatus());
    }

    public AnalysisStatusResponse getStatus(UUID analysisId, UUID userId) {
        AnalysisRequest request = analysisRequestRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ANALYSIS_NOT_FOUND));
        return AnalysisStatusResponse.from(request);
    }

    public AnalysisResultResponse getResult(UUID analysisId, UUID userId) {
        AnalysisRequest request = analysisRequestRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ANALYSIS_NOT_FOUND));

        if (!request.isCompleted()) {
            throw new BusinessException(ErrorCode.ANALYSIS_NOT_COMPLETED);
        }

        // Build rights summary
        var document = documentRepository.findByAnalysisRequestId(analysisId);
        List<String> rightsSummary = new ArrayList<>();
        int totalRights = 0;

        if (document.isPresent()) {
            var parsedRegistry = parsedRegistryRepository.findByDocumentId(document.get().getId());
            if (parsedRegistry.isPresent()) {
                List<Right> activeRights = rightRepository
                        .findByParsedRegistryIdAndIsCancelledFalse(parsedRegistry.get().getId());
                totalRights = activeRights.size();
                rightsSummary = activeRights.stream()
                        .collect(Collectors.groupingBy(Right::getRightTypeLabel, Collectors.counting()))
                        .entrySet().stream()
                        .map(e -> (e.getKey() != null ? e.getKey() : "기타") + " " + e.getValue() + "건")
                        .toList();
            }
        }

        return new AnalysisResultResponse(
                analysisId,
                request.getPropertyAddress(),
                totalRights,
                true,  // is_payment_required — always true before payment
                request.getExpectedWinningBid(),
                totalRights,
                rightsSummary
        );
    }

    private void validatePdfFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_FILE_TYPE, "파일이 비어있습니다.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE);
        }
        String contentType = Objects.toString(file.getContentType(), "");
        if (!contentType.equals("application/pdf")) {
            throw new BusinessException(ErrorCode.INVALID_FILE_TYPE);
        }
    }
}
