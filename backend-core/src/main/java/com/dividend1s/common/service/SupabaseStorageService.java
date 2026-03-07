package com.dividend1s.common.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@Slf4j
@Service
public class SupabaseStorageService {

    private final RestClient restClient;
    private final String supabaseUrl;

    public SupabaseStorageService(
            @Value("${supabase.url}") String supabaseUrl,
            @Value("${supabase.service-role-key}") String serviceRoleKey
    ) {
        this.supabaseUrl = supabaseUrl;
        this.restClient = RestClient.builder()
                .baseUrl(supabaseUrl + "/storage/v1")
                .defaultHeader("Authorization", "Bearer " + serviceRoleKey)
                .defaultHeader("apikey", serviceRoleKey)
                .build();
    }

    public String uploadPdf(byte[] pdfBytes, UUID analysisId, String fileName) {
        String storagePath = "documents/" + analysisId + "/" + fileName;
        restClient.post()
                .uri("/object/documents/{path}", storagePath)
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes)
                .retrieve()
                .toBodilessEntity();
        log.info("PDF uploaded to Supabase Storage: {}", storagePath);
        return storagePath;
    }

    public String generateSignedUrl(String storagePath, int expiresInSeconds) {
        var response = restClient.post()
                .uri("/object/sign/documents")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"expiresIn\":" + expiresInSeconds + ",\"url\":\"" + storagePath + "\"}")
                .retrieve()
                .body(java.util.Map.class);

        String signedUrl = response != null ? (String) response.get("signedURL") : null;
        return supabaseUrl + "/storage/v1" + signedUrl;
    }
}
