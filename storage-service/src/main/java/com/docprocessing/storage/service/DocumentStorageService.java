package com.docprocessing.storage.service;

import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.storage.entity.DocumentMetadata;
import com.docprocessing.storage.repository.DocumentMetadataRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentStorageService {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorageService.class);

    private final DocumentMetadataRepository repository;
    private final Counter storedCounter;
    private final Counter duplicateCounter;

    public DocumentStorageService(DocumentMetadataRepository repository, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.storedCounter = Counter.builder("storage.documents.stored").register(meterRegistry);
        this.duplicateCounter = Counter.builder("storage.documents.duplicate").register(meterRegistry);
    }

    @Transactional
    public DocumentMetadata store(MetadataTranslatedEvent event) {
        // DB-level idempotency: use the Kafka eventId as a unique key.
        // This survives service restarts unlike the in-memory ConcurrentHashMap approach.
        if (repository.existsByKafkaEventId(event.getEventId())) {
            log.warn("Duplicate MetadataTranslatedEvent skipped (DB check): eventId={}", event.getEventId());
            duplicateCounter.increment();
            return repository.findByFileId(event.getFileId()).orElseThrow();
        }

        DocumentMetadata entity = repository.findByFileId(event.getFileId())
                .orElse(new DocumentMetadata());

        entity.setFileId(event.getFileId());
        entity.setFolderId(event.getFolderId());
        entity.setFileName(event.getFileName());
        entity.setSourceLanguage(event.getSourceLanguage());
        entity.setTargetLanguage(event.getTargetLanguage());
        entity.setOriginalTitle(event.getOriginalTitle());
        entity.setOriginalDescription(event.getOriginalDescription());
        entity.setOriginalKeywords(event.getOriginalKeywords());
        entity.setTranslatedTitle(event.getTranslatedTitle());
        entity.setTranslatedDescription(event.getTranslatedDescription());
        entity.setTranslatedKeywords(event.getTranslatedKeywords());
        entity.setKafkaEventId(event.getEventId());

        DocumentMetadata saved = repository.save(entity);
        storedCounter.increment();

        log.info("Document metadata stored: fileId={} translatedTitle={}",
                event.getFileId(), event.getTranslatedTitle());

        return saved;
    }
}
