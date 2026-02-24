package com.dividend1s.report.repository;

import com.dividend1s.report.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    Optional<Report> findByAnalysisRequestId(UUID analysisRequestId);

    Optional<Report> findByAnalysisRequestIdAndIsAccessibleTrue(UUID analysisRequestId);
}
