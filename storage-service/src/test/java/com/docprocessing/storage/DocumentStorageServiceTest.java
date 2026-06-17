package com.docprocessing.storage;

import com.docprocessing.enums.Language;
import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.storage.entity.DocumentMetadata;
import com.docprocessing.storage.repository.DocumentMetadataRepository;
import com.docprocessing.storage.service.DocumentStorageService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentStorageServiceTest {

    @Mock
    private DocumentMetadataRepository repository;

    private DocumentStorageService service;

    @BeforeEach
    void setUp() {
        service = new DocumentStorageService(repository, new SimpleMeterRegistry());
    }

    @Test
    void store_shouldPersistAllTranslatedFields() {
        MetadataTranslatedEvent event = buildEvent("file-001", "event-001");
        DocumentMetadata saved = new DocumentMetadata();
        saved.setFileId("file-001");
        saved.setTranslatedTitle("Testdokument");

        when(repository.existsByKafkaEventId("event-001")).thenReturn(false);
        when(repository.findByFileId("file-001")).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(saved);

        DocumentMetadata result = service.store(event);

        ArgumentCaptor<DocumentMetadata> captor = ArgumentCaptor.forClass(DocumentMetadata.class);
        verify(repository).save(captor.capture());
        DocumentMetadata persisted = captor.getValue();

        assertThat(persisted.getFileId()).isEqualTo("file-001");
        assertThat(persisted.getFolderId()).isEqualTo("folder-001");
        assertThat(persisted.getTranslatedTitle()).isEqualTo("Testdokument");
        assertThat(persisted.getTranslatedKeywords()).containsExactly("Test", "Dokument");
        assertThat(persisted.getSourceLanguage()).isEqualTo(Language.ENGLISH);
        assertThat(persisted.getTargetLanguage()).isEqualTo(Language.GERMAN);
        assertThat(persisted.getKafkaEventId()).isEqualTo("event-001");
    }

    @Test
    void store_shouldSkipDuplicateEventIds() {
        MetadataTranslatedEvent event = buildEvent("file-002", "event-002");
        DocumentMetadata existing = new DocumentMetadata();
        existing.setFileId("file-002");

        when(repository.existsByKafkaEventId("event-002")).thenReturn(true);
        when(repository.findByFileId("file-002")).thenReturn(Optional.of(existing));

        DocumentMetadata result = service.store(event);

        verify(repository, never()).save(any());
        assertThat(result.getFileId()).isEqualTo("file-002");
    }

    @Test
    void store_shouldUpsertWhenFileIdAlreadyExistsButDifferentEvent() {
        MetadataTranslatedEvent event = buildEvent("file-003", "event-new");
        DocumentMetadata existing = new DocumentMetadata();
        existing.setFileId("file-003");

        when(repository.existsByKafkaEventId("event-new")).thenReturn(false);
        when(repository.findByFileId("file-003")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.store(event);

        // Should update the existing entity, not create a new one
        verify(repository, times(1)).save(existing);
    }

    @Test
    void store_shouldCountStoredDocuments_withMicrometer() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        DocumentStorageService svc = new DocumentStorageService(repository, registry);
        DocumentMetadata saved = new DocumentMetadata();

        when(repository.existsByKafkaEventId(any())).thenReturn(false);
        when(repository.findByFileId(any())).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(saved);

        svc.store(buildEvent("f1", "e1"));
        svc.store(buildEvent("f2", "e2"));
        svc.store(buildEvent("f3", "e3"));

        double count = registry.counter("storage.documents.stored").count();
        assertThat(count).isEqualTo(3.0);
    }

    private MetadataTranslatedEvent buildEvent(String fileId, String eventId) {
        MetadataTranslatedEvent event = new MetadataTranslatedEvent();
        event.setEventId(eventId);
        event.setFileId(fileId);
        event.setFolderId("folder-001");
        event.setFileName("test.pdf");
        event.setSourceLanguage(Language.ENGLISH);
        event.setTargetLanguage(Language.GERMAN);
        event.setOriginalTitle("Test Document");
        event.setTranslatedTitle("Testdokument");
        event.setOriginalDescription("A test document");
        event.setTranslatedDescription("Ein Testdokument");
        event.setOriginalKeywords(List.of("test", "document"));
        event.setTranslatedKeywords(List.of("Test", "Dokument"));
        return event;
    }
}
