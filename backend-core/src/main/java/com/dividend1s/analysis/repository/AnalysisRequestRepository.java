package com.dividend1s.analysis.repository;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.analysis.entity.AnalysisStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AnalysisRequestRepository extends JpaRepository<AnalysisRequest, UUID> {

    Page<AnalysisRequest> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Optional<AnalysisRequest> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndStatus(UUID userId, AnalysisStatus status);
}
