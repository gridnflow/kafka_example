package com.docprocessing.metadata.client;

import com.docprocessing.enums.FileType;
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
 * HTTP client that delegates metadata extraction to the Python business service.
 * Java owns only Kafka plumbing; all extraction logic lives in Python.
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
        this.restTemplate = new RestTemplate();
        this.successCounter = Counter.builder("python.client.extract.success").register(meterRegistry);
        this.errorCounter   = Counter.builder("python.client.extract.error").register(meterRegistry);
        this.latencyTimer   = Timer.builder("python.client.extract.latency").register(meterRegistry);
    }

    public ExtractResponse extract(String fileId, String fileName, FileType fileType, String fileLocation) {
        ExtractRequest body = new ExtractRequest(fileId, fileName, fileType.name(), fileLocation);
        HttpEntity<ExtractRequest> request = new HttpEntity<>(body, jsonHeaders());

        return latencyTimer.record(() -> {
            try {
                ResponseEntity<ExtractResponse> response = restTemplate.exchange(
                        baseUrl + "/extract", HttpMethod.POST, request, ExtractResponse.class
                );
                successCounter.increment();
                log.info("Python extract OK: fileId={} language={} title={}",
                        fileId,
                        response.getBody() != null ? response.getBody().language() : "?",
                        response.getBody() != null ? response.getBody().title() : "?");
                return response.getBody();
            } catch (Exception e) {
                errorCounter.increment();
                log.error("Python extract FAILED: fileId={} error={}", fileId, e.getMessage());
                return fallbackExtract(fileId, fileName, fileType);
            }
        });
    }

    private ExtractResponse fallbackExtract(String fileId, String fileName, FileType fileType) {
        String title = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        return new ExtractResponse(fileId, title, fileType.name() + " document",
                List.of(), Language.UNKNOWN.name(), 0, 1);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    // ── Request / Response records ────────────────────────────────────────────

    public record ExtractRequest(
            @JsonProperty("file_id")       String fileId,
            @JsonProperty("file_name")     String fileName,
            @JsonProperty("file_type")     String fileType,
            @JsonProperty("file_location") String fileLocation
    ) {}

    public record ExtractResponse(
            @JsonProperty("file_id")         String fileId,
            @JsonProperty("title")           String title,
            @JsonProperty("description")     String description,
            @JsonProperty("keywords")        List<String> keywords,
            @JsonProperty("language")        String language,
            @JsonProperty("character_count") long characterCount,
            @JsonProperty("page_count")      int pageCount
    ) {}
}
