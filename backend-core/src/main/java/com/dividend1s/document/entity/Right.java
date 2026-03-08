package com.dividend1s.document.entity;

import com.dividend1s.common.entity.BaseEntity;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDate;
import java.util.Map;

/**
 * 등기부등본 갑구/을구 개별 권리 관계.
 * right_type 표준값은 docs/03-db-schema.md 참고.
 */
@Entity
@Table(name = "rights")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Right extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parsed_registry_id", nullable = false)
    private ParsedRegistry parsedRegistry;

    // 'A': 갑구, 'B': 을구
    @Column(name = "section_type", nullable = false, columnDefinition = "char(1)")
    private String sectionType;

    @Column(name = "registration_number", length = 50)
    private String registrationNumber;

    @Column(name = "receipt_number", length = 50)
    private String receiptNumber;

    @Column(name = "receipt_date")
    private LocalDate receiptDate;

    // 설정일자 — 배당 순위 기준
    @Column(name = "registration_cause_date")
    private LocalDate registrationCauseDate;

    @Column(name = "registration_cause", length = 200)
    private String registrationCause;

    // 표준화된 권리 유형: mortgage / fixed_mortgage / provisional_attachment /
    // attachment / lease_right / superficies / ownership / ownership_transfer / other
    @Column(name = "right_type", nullable = false, length = 50)
    private String rightType;

    @Column(name = "right_type_label", length = 100)
    private String rightTypeLabel;

    @Column(name = "creditor_name", length = 200)
    private String creditorName;

    @Column(name = "debtor_name", length = 200)
    private String debtorName;

    @Column(name = "obligor_name", length = 200)
    private String obligorName;

    // 채권최고액 (근저당) — 원 단위
    @Column(name = "max_claim_amount")
    private Long maxClaimAmount;

    // 청구금액 / 전세금 — 원 단위
    @Column(name = "principal_amount")
    private Long principalAmount;

    @Column(name = "is_cancelled", nullable = false)
    @Builder.Default
    private boolean isCancelled = false;

    @Column(name = "cancel_date")
    private LocalDate cancelDate;

    @Column(name = "cancel_cause", length = 200)
    private String cancelCause;

    @Type(JsonType.class)
    @Column(name = "raw_data", columnDefinition = "jsonb")
    private Map<String, Object> rawData;

    // AI 파싱 메타데이터 (Tier 1)
    @Column(name = "confidence_score")
    private Integer confidenceScore;

    @Column(name = "parsing_method", nullable = false, length = 20)
    @Builder.Default
    private String parsingMethod = "regex";

    @Column(name = "sort_order")
    private Integer sortOrder;
}
