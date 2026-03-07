package com.dividend1s.dividend.repository;

import com.dividend1s.dividend.entity.DividendDistributionItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DividendDistributionItemRepository extends JpaRepository<DividendDistributionItem, UUID> {
    List<DividendDistributionItem> findByDividendCalculationIdOrderBySortOrderAsc(UUID dividendCalculationId);
}
