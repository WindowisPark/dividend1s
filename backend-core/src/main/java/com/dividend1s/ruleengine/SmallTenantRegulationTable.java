package com.dividend1s.ruleengine;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 소액임차인 최우선변제금 지역별/시점별 기준표.
 * 주택임대차보호법 시행령 별표에 따른 기준.
 *
 * 현재: 2023-02-21 시행 기준 (최신 시행령 반영).
 * 향후 법령 변경 시 enum 값 추가 또는 DB 기반 관리로 전환.
 */
@Getter
@RequiredArgsConstructor
public enum SmallTenantRegulationTable {

    SEOUL("seoul", "서울특별시", 165_000_000L, 55_000_000L),
    METROPOLITAN_OVERSAN("metropolitan_oversan", "과밀억제권역 (수도권)", 145_000_000L, 48_000_000L),
    METROPOLITAN_CITY("metropolitan_city", "광역시 등", 80_000_000L, 27_000_000L),
    OTHER("other", "기타 지역", 70_000_000L, 23_000_000L);

    private final String code;
    private final String label;
    private final long threshold;     // 보증금 기준액 (이하여야 소액임차인)
    private final long maxDividend;   // 최우선변제금 한도

    public static SmallTenantRegulationTable fromCode(String code) {
        for (SmallTenantRegulationTable reg : values()) {
            if (reg.code.equals(code)) return reg;
        }
        return OTHER;
    }
}
