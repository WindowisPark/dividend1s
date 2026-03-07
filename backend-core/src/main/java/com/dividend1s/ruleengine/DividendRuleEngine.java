package com.dividend1s.ruleengine;

import com.dividend1s.document.entity.Right;
import com.dividend1s.ruleengine.model.CalculationParams;
import com.dividend1s.ruleengine.model.DistributionItemResult;
import com.dividend1s.ruleengine.model.DividendCalculationResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 배당 계산 Rule Engine.
 *
 * 배당 순위 (docs/00-index.md):
 *   1순위: 경매집행비용
 *   2순위: 당해세 (국세 + 지방세)
 *   3순위: 최우선변제금 (소액임차인)
 *   4순위: 설정일자순 담보물권 (receipt_date ASC)
 *   5순위: 일반채권 (안분 배당)
 *
 * 금액 계산: BigDecimal 사용, DB 저장 시 long 변환.
 */
@Slf4j
@Component
public class DividendRuleEngine {

    public static final String VERSION = "1.0.0";

    private static final Set<String> SECURED_CLAIM_TYPES = Set.of(
            "mortgage", "fixed_mortgage", "provisional_attachment",
            "attachment", "lease_right", "superficies"
    );

    public DividendCalculationResult calculate(List<Right> activeRights, CalculationParams params) {
        BigDecimal remainingPool = BigDecimal.valueOf(params.getExpectedWinningBid());
        List<DistributionItemResult> items = new ArrayList<>();
        int sortOrder = 1;

        // ── 1순위: 경매집행비용 ──
        long executionCost = Math.round(params.getExpectedWinningBid() * params.getExecutionCostRate());
        BigDecimal executionCostBd = BigDecimal.valueOf(executionCost);
        BigDecimal distributed1 = executionCostBd.min(remainingPool);
        remainingPool = remainingPool.subtract(distributed1);
        items.add(DistributionItemResult.builder()
                .itemType("execution_cost")
                .creditorName("경매집행비용")
                .priorityRank(1)
                .claimedAmount(executionCost)
                .distributedAmount(distributed1.longValue())
                .distributionRate(rate(distributed1, executionCostBd))
                .sortOrder(sortOrder++)
                .build());

        // ── 2순위: 당해세 ──
        if (params.getNationalTaxAmount() > 0) {
            BigDecimal claimed = BigDecimal.valueOf(params.getNationalTaxAmount());
            BigDecimal dist = claimed.min(remainingPool);
            remainingPool = remainingPool.subtract(dist);
            items.add(DistributionItemResult.builder()
                    .itemType("national_tax")
                    .creditorName("국세 당해세")
                    .priorityRank(2)
                    .claimedAmount(params.getNationalTaxAmount())
                    .distributedAmount(dist.longValue())
                    .distributionRate(rate(dist, claimed))
                    .sortOrder(sortOrder++)
                    .build());
        }
        if (params.getLocalTaxAmount() > 0) {
            BigDecimal claimed = BigDecimal.valueOf(params.getLocalTaxAmount());
            BigDecimal dist = claimed.min(remainingPool);
            remainingPool = remainingPool.subtract(dist);
            items.add(DistributionItemResult.builder()
                    .itemType("local_tax")
                    .creditorName("지방세 당해세")
                    .priorityRank(2)
                    .claimedAmount(params.getLocalTaxAmount())
                    .distributedAmount(dist.longValue())
                    .distributionRate(rate(dist, claimed))
                    .sortOrder(sortOrder++)
                    .build());
        }

        // ── 3순위: 최우선변제금 (소액임차인) ──
        if (params.getSmallTenantCount() > 0 && params.getSmallTenantMaxDividend() > 0) {
            List<Right> smallTenants = activeRights.stream()
                    .filter(r -> "lease_right".equals(r.getRightType()))
                    .filter(r -> {
                        long amount = r.getPrincipalAmount() != null ? r.getPrincipalAmount() : 0;
                        return amount > 0 && amount <= params.getSmallTenantThreshold();
                    })
                    .limit(params.getSmallTenantCount())
                    .toList();

            for (Right tenant : smallTenants) {
                BigDecimal maxDiv = BigDecimal.valueOf(params.getSmallTenantMaxDividend());
                BigDecimal dist = maxDiv.min(remainingPool);
                remainingPool = remainingPool.subtract(dist);
                items.add(DistributionItemResult.builder()
                        .rightId(tenant.getId())
                        .itemType("small_tenant")
                        .creditorName(tenant.getCreditorName() != null ? tenant.getCreditorName() : "소액임차인")
                        .priorityRank(3)
                        .claimedAmount(params.getSmallTenantMaxDividend())
                        .distributedAmount(dist.longValue())
                        .distributionRate(rate(dist, maxDiv))
                        .sortOrder(sortOrder++)
                        .build());
            }
        }

        // ── 4순위: 설정일자순 담보물권 (receipt_date ASC) ──
        List<Right> securedRights = activeRights.stream()
                .filter(r -> SECURED_CLAIM_TYPES.contains(r.getRightType()))
                .filter(r -> !isSmallTenantAlreadyDistributed(r, items))
                .sorted(Comparator
                        .comparing((Right r) -> r.getReceiptDate() != null ? r.getReceiptDate() : java.time.LocalDate.MAX)
                        .thenComparing(r -> r.getSortOrder() != null ? r.getSortOrder() : Integer.MAX_VALUE))
                .toList();

        for (Right right : securedRights) {
            long claimedLong = getClaimAmount(right);
            if (claimedLong <= 0) continue;

            BigDecimal claimed = BigDecimal.valueOf(claimedLong);
            BigDecimal dist = claimed.min(remainingPool);
            remainingPool = remainingPool.subtract(dist);

            items.add(DistributionItemResult.builder()
                    .rightId(right.getId())
                    .itemType(right.getRightType())
                    .creditorName(right.getCreditorName())
                    .priorityRank(4)
                    .claimedAmount(claimedLong)
                    .distributedAmount(dist.longValue())
                    .distributionRate(rate(dist, claimed))
                    .sortOrder(sortOrder++)
                    .build());
        }

        // ── 5순위: 일반채권 (안분 배당) ──
        List<Right> generalRights = activeRights.stream()
                .filter(r -> !SECURED_CLAIM_TYPES.contains(r.getRightType()))
                .filter(r -> !"ownership".equals(r.getRightType()))
                .filter(r -> !"ownership_transfer".equals(r.getRightType()))
                .filter(r -> !isSmallTenantAlreadyDistributed(r, items))
                .filter(r -> getClaimAmount(r) > 0)
                .toList();

        if (!generalRights.isEmpty() && remainingPool.compareTo(BigDecimal.ZERO) > 0) {
            long totalClaimed = generalRights.stream()
                    .mapToLong(this::getClaimAmount)
                    .sum();
            BigDecimal totalClaimedBd = BigDecimal.valueOf(totalClaimed);

            for (Right right : generalRights) {
                long claimedLong = getClaimAmount(right);
                BigDecimal claimed = BigDecimal.valueOf(claimedLong);
                BigDecimal proportion = totalClaimedBd.compareTo(BigDecimal.ZERO) > 0
                        ? claimed.divide(totalClaimedBd, 10, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                BigDecimal dist = remainingPool.multiply(proportion).setScale(0, RoundingMode.HALF_UP);
                dist = dist.min(claimed);

                items.add(DistributionItemResult.builder()
                        .rightId(right.getId())
                        .itemType("other")
                        .creditorName(right.getCreditorName())
                        .priorityRank(5)
                        .claimedAmount(claimedLong)
                        .distributedAmount(dist.longValue())
                        .distributionRate(rate(dist, claimed))
                        .sortOrder(sortOrder++)
                        .build());
            }
            // Recalculate remaining after proportional distribution
            long totalDist5 = items.stream()
                    .filter(i -> i.getPriorityRank() == 5)
                    .mapToLong(DistributionItemResult::getDistributedAmount)
                    .sum();
            remainingPool = remainingPool.subtract(BigDecimal.valueOf(totalDist5));
        }

        long totalDistributed = items.stream()
                .mapToLong(DistributionItemResult::getDistributedAmount)
                .sum();

        Map<String, Object> calcParams = new LinkedHashMap<>();
        calcParams.put("region", params.getRegion());
        calcParams.put("execution_cost_rate", params.getExecutionCostRate());
        calcParams.put("small_tenant_threshold", params.getSmallTenantThreshold());
        calcParams.put("small_tenant_max_dividend", params.getSmallTenantMaxDividend());
        calcParams.put("small_tenant_count", params.getSmallTenantCount());

        log.info("배당 계산 완료: 낙찰가={}, 총배당={}, 잔여={}",
                params.getExpectedWinningBid(), totalDistributed, remainingPool.longValue());

        return DividendCalculationResult.builder()
                .expectedWinningBid(params.getExpectedWinningBid())
                .auctionExecutionCost(executionCost)
                .nationalTaxAmount(params.getNationalTaxAmount())
                .localTaxAmount(params.getLocalTaxAmount())
                .totalDistributable(params.getExpectedWinningBid())
                .totalDistributed(totalDistributed)
                .remainingAfterDist(remainingPool.longValue())
                .distributionItems(items)
                .calculationParams(calcParams)
                .build();
    }

    private long getClaimAmount(Right right) {
        // 근저당: max_claim_amount, 기타: principal_amount
        if ("mortgage".equals(right.getRightType()) || "fixed_mortgage".equals(right.getRightType())) {
            return right.getMaxClaimAmount() != null ? right.getMaxClaimAmount() : 0;
        }
        return right.getPrincipalAmount() != null ? right.getPrincipalAmount() : 0;
    }

    private boolean isSmallTenantAlreadyDistributed(Right right, List<DistributionItemResult> items) {
        return items.stream()
                .anyMatch(i -> right.getId() != null && right.getId().equals(i.getRightId()));
    }

    private BigDecimal rate(BigDecimal distributed, BigDecimal claimed) {
        if (claimed.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return distributed.multiply(BigDecimal.valueOf(100))
                .divide(claimed, 4, RoundingMode.HALF_UP);
    }
}
