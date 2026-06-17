package com.docprocessing.translation.service;

import com.docprocessing.enums.Language;
import com.docprocessing.events.MetadataExtractedEvent;
import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.translation.client.PythonBusinessServiceClient;
import com.docprocessing.translation.client.PythonBusinessServiceClient.TranslateResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Kafka plumbing only — translation logic delegated to Python service via HTTP.
 */
@Service
public class TranslationService {

    private static final Logger log = LoggerFactory.getLogger(TranslationService.class);
    private static final Language TARGET_LANGUAGE = Language.GERMAN;

    private final PythonBusinessServiceClient pythonClient;
    private final Counter translatedCounter;

    public TranslationService(PythonBusinessServiceClient pythonClient, MeterRegistry meterRegistry) {
        this.pythonClient      = pythonClient;
        this.translatedCounter = Counter.builder("translation.completed.total").register(meterRegistry);
    }

    public MetadataTranslatedEvent translate(MetadataExtractedEvent event) {
        Language source = event.getLanguage() != Language.UNKNOWN ? event.getLanguage() : Language.ENGLISH;

        log.info("Calling Python translate: fileId={} {} → {}", event.getFileId(), source, TARGET_LANGUAGE);

        TranslateResponse result = pythonClient.translate(
                event.getFileId(),
                source,
                TARGET_LANGUAGE,
                event.getTitle(),
                event.getDescription(),
                event.getKeywords() != null ? event.getKeywords() : List.of()
        );

        translatedCounter.increment();

        MetadataTranslatedEvent out = new MetadataTranslatedEvent();
        out.setFileId(event.getFileId());
        out.setFolderId(event.getFolderId());
        out.setFileName(event.getFileName());
        out.setSourceLanguage(Language.valueOf(result.sourceLanguage()));
        out.setTargetLanguage(Language.valueOf(result.targetLanguage()));
        out.setTranslatedTitle(result.translatedTitle());
        out.setTranslatedDescription(result.translatedDescription());
        out.setTranslatedKeywords(result.translatedKeywords());
        out.setOriginalTitle(result.originalTitle());
        out.setOriginalDescription(result.originalDescription());
        out.setOriginalKeywords(result.originalKeywords());
        return out;
    }
}
