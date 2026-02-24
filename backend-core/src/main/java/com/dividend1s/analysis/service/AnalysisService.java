package com.dividend1s.analysis.service;

import com.dividend1s.analysis.dto.AnalysisCreateResponse;
import com.dividend1s.analysis.dto.AnalysisStatusResponse;
import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.repository.AnalysisRequestRepository;
import com.dividend1s.auth.entity.User;
import com.dividend1s.auth.repository.UserRepository;
import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import com.dividend1s.parsing.client.ParsingServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisService {

    private static final long MAX_FILE_BYTES = 20L * 1024 * 1024; // 20MB

    private final AnalysisRequestRepository analysisRequestRepository;
    private final UserRepository userRepository;
    private final ParsingServiceClient parsingServiceClient;

    @Transactional
    public AnalysisCreateResponse createAnalysis(
            UUID userId,
            MultipartFile file,
            Long expectedWinningBid,
            String propertyType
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

        // TODO: Supabase Storage에 PDF 업로드
        // TODO: 파싱 서비스 호출 → Rule Engine 실행 → 리포트 생성 (현재 스켈레톤)
        // parsingServiceClient.parse(file, analysisRequest.getId());

        return new AnalysisCreateResponse(analysisRequest.getId(), analysisRequest.getStatus());
    }

    public AnalysisStatusResponse getStatus(UUID analysisId, UUID userId) {
        AnalysisRequest request = analysisRequestRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ANALYSIS_NOT_FOUND));
        return AnalysisStatusResponse.from(request);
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
