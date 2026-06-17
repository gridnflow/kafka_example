package com.docprocessing.metadata.service;

import com.docprocessing.enums.Language;
import com.docprocessing.events.FileUploadedEvent;
import com.docprocessing.events.MetadataExtractedEvent;
import com.docprocessing.metadata.client.PythonBusinessServiceClient;
import com.docprocessing.metadata.client.PythonBusinessServiceClient.ExtractResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Kafka plumbing only — business logic delegated to Python service via HTTP.
 */
@Service
public class MetadataExtractionService {

    private static final Logger log = LoggerFactory.getLogger(MetadataExtractionService.class);

    private final PythonBusinessServiceClient pythonClient;
    private final Counter extractedCounter;

    public MetadataExtractionService(PythonBusinessServiceClient pythonClient, MeterRegistry meterRegistry) {
        this.pythonClient     = pythonClient;
        this.extractedCounter = Counter.builder("metadata.extracted.total").register(meterRegistry);
    }

    public MetadataExtractedEvent extract(FileUploadedEvent event) {
        log.info("Calling Python extract: fileId={} fileName={}", event.getFileId(), event.getFileName());

        ExtractResponse result = pythonClient.extract(
                event.getFileId(),
                event.getFileName(),
                event.getFileType(),
                event.getFileLocation()
        );

        extractedCounter.increment();

        MetadataExtractedEvent out = new MetadataExtractedEvent();
        out.setFileId(event.getFileId());
        out.setFolderId(event.getFolderId());
        out.setFileName(event.getFileName());
        out.setFileType(event.getFileType());
        out.setLanguage(Language.valueOf(result.language()));
        out.setTitle(result.title());
        out.setDescription(result.description());
        out.setKeywords(result.keywords());
        out.setCharacterCount(result.characterCount());
        out.setPageCount(result.pageCount());
        return out;
    }
}
