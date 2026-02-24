package com.dividend1s.document.entity;

import com.dividend1s.common.entity.BaseEntity;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "parsed_registries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ParsedRegistry extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    private Document document;

    @Column(name = "property_address", columnDefinition = "TEXT")
    private String propertyAddress;

    @Type(JsonType.class)
    @Column(name = "property_details", columnDefinition = "jsonb")
    private Map<String, Object> propertyDetails;

    // 갑구 전체 원시 배열 (디버깅용)
    @Type(JsonType.class)
    @Column(name = "section_a_raw", columnDefinition = "jsonb")
    private Object sectionARaw;

    // 을구 전체 원시 배열 (디버깅용)
    @Type(JsonType.class)
    @Column(name = "section_b_raw", columnDefinition = "jsonb")
    private Object sectionBRaw;

    @Column(name = "parser_version", nullable = false, length = 20)
    private String parserVersion;

    @Column(name = "parsed_at", nullable = false)
    @Builder.Default
    private OffsetDateTime parsedAt = OffsetDateTime.now();
}
