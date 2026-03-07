package com.dividend1s.dividend.repository;

import com.dividend1s.dividend.entity.DividendCalculation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DividendCalculationRepository extends JpaRepository<DividendCalculation, UUID> {
    Optional<DividendCalculation> findByAnalysisRequestId(UUID analysisRequestId);
}
