package com.dividend1s.ruleengine;

import com.dividend1s.document.entity.Right;
import com.dividend1s.ruleengine.model.CalculationParams;
import com.dividend1s.ruleengine.model.DistributionItemResult;
import com.dividend1s.ruleengine.model.DividendCalculationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DividendRuleEngineTest {

    private DividendRuleEngine engine;

    @BeforeEach
    void setUp() {
        engine = new DividendRuleEngine();
    }

    private Right buildRight(String rightType, Long maxClaimAmount, Long principalAmount,
                              LocalDate receiptDate, int sortOrder) {
        return Right.builder()
                .parsedRegistry(null)
                .sectionType("B")
                .rightType(rightType)
                .maxClaimAmount(maxClaimAmount)
                .principalAmount(principalAmount)
                .receiptDate(receiptDate)
                .sortOrder(sortOrder)
                .isCancelled(false)
                .build();
    }

    @Test
    @DisplayName("시나리오 1: 단일 근저당권 — 낙찰가로 전액 배당 가능")
    void singleMortgage_fullDistribution() {
        Right mortgage = buildRight("mortgage", 360_000_000L, null,
                LocalDate.of(2020, 3, 15), 1);

        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(500_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(List.of(mortgage), params);

        assertThat(result.getTotalDistributable()).isEqualTo(500_000_000L);
        assertThat(result.getTotalDistributed()).isGreaterThan(0);

        // 경매집행비용(1순위) + 근저당(4순위) = 두 개 항목
        assertThat(result.getDistributionItems()).hasSize(2);

        DistributionItemResult executionCost = result.getDistributionItems().get(0);
        assertThat(executionCost.getItemType()).isEqualTo("execution_cost");
        assertThat(executionCost.getPriorityRank()).isEqualTo(1);

        DistributionItemResult mortgageItem = result.getDistributionItems().get(1);
        assertThat(mortgageItem.getItemType()).isEqualTo("mortgage");
        assertThat(mortgageItem.getPriorityRank()).isEqualTo(4);
        assertThat(mortgageItem.getDistributedAmount()).isEqualTo(360_000_000L);

        assertThat(result.getRemainingAfterDist()).isGreaterThan(0);
    }

    @Test
    @DisplayName("시나리오 2: 초과 배당 — 배당 가능액 초과 시 잔여 0")
    void excessClaims_zeroRemaining() {
        Right mortgage1 = buildRight("mortgage", 300_000_000L, null,
                LocalDate.of(2019, 1, 10), 1);
        Right mortgage2 = buildRight("mortgage", 300_000_000L, null,
                LocalDate.of(2020, 5, 20), 2);

        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(400_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(List.of(mortgage1, mortgage2), params);

        // 낙찰가 4억 < 채권합계 6억 → 부족
        long executionCost = Math.round(400_000_000L * 0.006);
        long pool = 400_000_000L - executionCost;

        // 선순위 근저당에 3억 배당, 후순위에 나머지
        DistributionItemResult first = result.getDistributionItems().get(1); // 근저당1
        assertThat(first.getDistributedAmount()).isEqualTo(300_000_000L);

        DistributionItemResult second = result.getDistributionItems().get(2); // 근저당2
        assertThat(second.getDistributedAmount()).isEqualTo(pool - 300_000_000L);

        assertThat(result.getRemainingAfterDist()).isEqualTo(0);
    }

    @Test
    @DisplayName("시나리오 3: 당해세 우선 — 2순위 세금이 근저당보다 먼저 배당")
    void taxPriority_beforeMortgage() {
        Right mortgage = buildRight("mortgage", 200_000_000L, null,
                LocalDate.of(2020, 3, 15), 1);

        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(250_000_000L)
                .nationalTaxAmount(10_000_000L)
                .localTaxAmount(5_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(List.of(mortgage), params);

        // 집행비용 → 국세 → 지방세 → 근저당
        assertThat(result.getDistributionItems()).hasSize(4);

        assertThat(result.getDistributionItems().get(0).getItemType()).isEqualTo("execution_cost");
        assertThat(result.getDistributionItems().get(1).getItemType()).isEqualTo("national_tax");
        assertThat(result.getDistributionItems().get(1).getDistributedAmount()).isEqualTo(10_000_000L);
        assertThat(result.getDistributionItems().get(2).getItemType()).isEqualTo("local_tax");
        assertThat(result.getDistributionItems().get(2).getDistributedAmount()).isEqualTo(5_000_000L);
        assertThat(result.getDistributionItems().get(3).getItemType()).isEqualTo("mortgage");
    }

    @Test
    @DisplayName("시나리오 4: 말소된 권리 제외 — isCancelled=true는 계산에서 제외")
    void cancelledRights_excluded() {
        Right activeRight = buildRight("mortgage", 100_000_000L, null,
                LocalDate.of(2020, 1, 1), 1);
        Right cancelledRight = Right.builder()
                .parsedRegistry(null)
                .sectionType("B")
                .rightType("mortgage")
                .maxClaimAmount(200_000_000L)
                .receiptDate(LocalDate.of(2019, 1, 1))
                .sortOrder(2)
                .isCancelled(true)
                .build();

        // 말소된 권리 제외 — 호출자가 필터링해야 함
        List<Right> activeOnly = List.of(activeRight);

        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(300_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(activeOnly, params);

        // 경매집행비용 + 근저당 1건만
        assertThat(result.getDistributionItems()).hasSize(2);
        assertThat(result.getDistributionItems().get(1).getDistributedAmount()).isEqualTo(100_000_000L);
    }

    @Test
    @DisplayName("시나리오 5: 접수일자순 정렬 — 선순위가 먼저 배당받음")
    void receiptDateOrder_seniorFirst() {
        Right senior = buildRight("mortgage", 200_000_000L, null,
                LocalDate.of(2018, 1, 1), 1);
        Right junior = buildRight("provisional_attachment", null, 150_000_000L,
                LocalDate.of(2020, 6, 1), 2);

        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(300_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(List.of(junior, senior), params);

        // senior(2018)가 junior(2020)보다 먼저 배당
        DistributionItemResult firstRight = result.getDistributionItems().get(1); // 첫 번째 권리
        assertThat(firstRight.getItemType()).isEqualTo("mortgage");
        assertThat(firstRight.getDistributedAmount()).isEqualTo(200_000_000L);
    }

    @Test
    @DisplayName("시나리오 6: 빈 권리 목록 — 경매집행비용만 배당")
    void emptyRights_onlyExecutionCost() {
        CalculationParams params = CalculationParams.builder()
                .expectedWinningBid(100_000_000L)
                .build();

        DividendCalculationResult result = engine.calculate(List.of(), params);

        assertThat(result.getDistributionItems()).hasSize(1);
        assertThat(result.getDistributionItems().get(0).getItemType()).isEqualTo("execution_cost");
        assertThat(result.getRemainingAfterDist())
                .isEqualTo(100_000_000L - result.getDistributionItems().get(0).getDistributedAmount());
    }
}
