package com.dividend1s.parsing.client;

import com.dividend1s.common.exception.BusinessException;
import com.dividend1s.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * Python FastAPI Parsing Service 호출 클라이언트.
 * docs/05-api-contracts.md 의 POST /parse/registry 스펙을 따른다.
 */
@Slf4j
@Component
public class ParsingServiceClient {

    private final RestClient restClient;

    public ParsingServiceClient(@Qualifier("parsingRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> parse(MultipartFile file, UUID analysisId) {
        try {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new MultipartFileResource(file));
            body.add("analysis_id", analysisId.toString());

            return restClient.post()
                    .uri("/parse/registry")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

        } catch (RestClientException e) {
            log.error("Parsing service call failed: analysisId={}, error={}", analysisId, e.getMessage());
            throw new BusinessException(ErrorCode.PARSING_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * MultipartFile을 RestClient가 전송할 수 있는 Resource로 변환
     */
    private static class MultipartFileResource extends ByteArrayResource {

        private final String filename;

        MultipartFileResource(MultipartFile file) {
            super(readBytes(file));
            this.filename = file.getOriginalFilename();
        }

        @Override
        public String getFilename() {
            return filename;
        }

        private static byte[] readBytes(MultipartFile file) {
            try {
                return file.getBytes();
            } catch (IOException e) {
                throw new RuntimeException("Failed to read multipart file", e);
            }
        }
    }
}
