package com.docprocessing.translation.client;

import com.docprocessing.enums.Language;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * HTTP client that delegates translation to the Python business service.
 */
@Component
public class PythonBusinessServiceClient {

    private static final Logger log = LoggerFactory.getLogger(PythonBusinessServiceClient.class);

    @Value("${python.business-service.url:http://localhost:8090}")
    private String baseUrl;

    private final RestTemplate restTemplate;
    private final Counter successCounter;
    private final Counter errorCounter;
    private final Timer latencyTimer;

    public PythonBusinessServiceClient(MeterRegistry meterRegistry) {
        this.restTemplate   = new RestTemplate();
        this.successCounter = Counter.builder("python.client.translate.success").register(meterRegistry);
        this.errorCounter   = Counter.builder("python.client.translate.error").register(meterRegistry);
        this.latencyTimer   = Timer.builder("python.client.translate.latency").register(meterRegistry);
    }

    public TranslateResponse translate(String fileId, Language sourceLanguage, Language targetLanguage,
                                        String title, String description, List<String> keywords) {
        TranslateRequest body = new TranslateRequest(
                fileId, sourceLanguage.name(), targetLanguage.name(), title, description, keywords
        );
        HttpEntity<TranslateRequest> request = new HttpEntity<>(body, jsonHeaders());

        return latencyTimer.record(() -> {
            try {
                ResponseEntity<TranslateResponse> response = restTemplate.exchange(
                        baseUrl + "/translate", HttpMethod.POST, request, TranslateResponse.class
                );
                successCounter.increment();
                log.info("Python translate OK: fileId={} translatedTitle={}",
                        fileId,
                        response.getBody() != null ? response.getBody().translatedTitle() : "?");
                return response.getBody();
            } catch (Exception e) {
                errorCounter.increment();
                log.error("Python translate FAILED: fileId={} error={}", fileId, e.getMessage());
                return fallbackTranslate(fileId, sourceLanguage, targetLanguage, title, description, keywords);
            }
        });
    }

    private TranslateResponse fallbackTranslate(String fileId, Language source, Language target,
                                                  String title, String desc, List<String> kw) {
        return new TranslateResponse(
                fileId, source.name(), target.name(),
                "[DE] " + title, "[DE] " + desc,
                kw.stream().map(k -> "[DE] " + k).toList(),
                title, desc, kw
        );
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    // ── Request / Response records ────────────────────────────────────────────

    public record TranslateRequest(
            @JsonProperty("file_id")          String fileId,
            @JsonProperty("source_language")   String sourceLanguage,
            @JsonProperty("target_language")   String targetLanguage,
            @JsonProperty("title")             String title,
            @JsonProperty("description")       String description,
            @JsonProperty("keywords")          List<String> keywords
    ) {}

    public record TranslateResponse(
            @JsonProperty("file_id")                 String fileId,
            @JsonProperty("source_language")          String sourceLanguage,
            @JsonProperty("target_language")          String targetLanguage,
            @JsonProperty("translated_title")         String translatedTitle,
            @JsonProperty("translated_description")   String translatedDescription,
            @JsonProperty("translated_keywords")      List<String> translatedKeywords,
            @JsonProperty("original_title")           String originalTitle,
            @JsonProperty("original_description")     String originalDescription,
            @JsonProperty("original_keywords")        List<String> originalKeywords
    ) {}
}
