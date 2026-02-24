package com.dividend1s.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 전체 에러 코드 정의.
 * docs/05-api-contracts.md 의 에러 코드 목록과 동기화 유지.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 인증
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "인증 토큰이 없거나 만료되었습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "FORBIDDEN", "접근 권한이 없습니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "이메일 또는 비밀번호가 올바르지 않습니다."),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "이미 사용 중인 이메일입니다."),

    // 리소스
    NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "요청한 리소스를 찾을 수 없습니다."),
    ANALYSIS_NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "분석 요청을 찾을 수 없습니다."),

    // 분석
    ANALYSIS_NOT_COMPLETED(HttpStatus.BAD_REQUEST, "ANALYSIS_NOT_COMPLETED", "분석이 아직 완료되지 않았습니다."),
    PARSING_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "PARSING_FAILED", "PDF 파싱 중 오류가 발생했습니다."),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, "INVALID_FILE_TYPE", "PDF 파일만 업로드 가능합니다."),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "파일 크기는 20MB를 초과할 수 없습니다."),

    // 결제
    PAYMENT_REQUIRED(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED", "리포트 열람을 위해 결제가 필요합니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "PAYMENT_AMOUNT_MISMATCH", "결제 금액이 일치하지 않습니다."),
    PAYMENT_ALREADY_COMPLETED(HttpStatus.CONFLICT, "PAYMENT_ALREADY_COMPLETED", "이미 결제가 완료된 분석입니다."),

    // 서버 내부
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "서버 내부 오류가 발생했습니다."),
    PARSING_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "PARSING_SERVICE_UNAVAILABLE", "파싱 서비스에 연결할 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
