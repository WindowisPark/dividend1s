package com.dividend1s.document.entity;

import com.dividend1s.analysis.entity.AnalysisRequest;
import com.dividend1s.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "documents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Document extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_request_id", nullable = false)
    private AnalysisRequest analysisRequest;

    @Column(name = "file_name", nullable = false, length = 500)
    private String fileName;

    @Column(name = "storage_path", nullable = false, columnDefinition = "TEXT")
    private String storagePath;

    @Column(name = "file_size_bytes")
    private Integer fileSizeBytes;

    @Column(name = "mime_type", length = 100)
    @Builder.Default
    private String mimeType = "application/pdf";

    @Column(name = "raw_text", columnDefinition = "TEXT")
    private String rawText;

    @Enumerated(EnumType.STRING)
    @Column(name = "parsing_status", nullable = false, length = 20)
    @Builder.Default
    private ParsingStatus parsingStatus = ParsingStatus.PENDING;

    @Column(name = "parsing_error", columnDefinition = "TEXT")
    private String parsingError;

    @Column(name = "parsing_started_at")
    private OffsetDateTime parsingStartedAt;

    @Column(name = "parsing_completed_at")
    private OffsetDateTime parsingCompletedAt;

    public void startParsing() {
        this.parsingStatus = ParsingStatus.PROCESSING;
        this.parsingStartedAt = OffsetDateTime.now();
    }

    public void completeParsing(String rawText) {
        this.rawText = rawText;
        this.parsingStatus = ParsingStatus.COMPLETED;
        this.parsingCompletedAt = OffsetDateTime.now();
    }

    public void failParsing(String error) {
        this.parsingStatus = ParsingStatus.FAILED;
        this.parsingError = error;
        this.parsingCompletedAt = OffsetDateTime.now();
    }
}
