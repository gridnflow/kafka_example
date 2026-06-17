package com.docprocessing.events;

import com.docprocessing.enums.FileType;
import com.docprocessing.enums.Language;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventSerializationTest {

    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Test
    void fileUploadedEvent_shouldSerializeAndDeserialize() throws Exception {
        FileUploadedEvent original = new FileUploadedEvent(
                "folder-abc", "file-001", "report.pdf",
                FileType.PDF, "/uploads/report.pdf", 204800L
        );

        String json = mapper.writeValueAsString(original);
        FileUploadedEvent deserialized = mapper.readValue(json, FileUploadedEvent.class);

        assertThat(deserialized.getEventId()).isEqualTo(original.getEventId());
        assertThat(deserialized.getFolderId()).isEqualTo("folder-abc");
        assertThat(deserialized.getFileId()).isEqualTo("file-001");
        assertThat(deserialized.getFileName()).isEqualTo("report.pdf");
        assertThat(deserialized.getFileType()).isEqualTo(FileType.PDF);
        assertThat(deserialized.getFileSizeBytes()).isEqualTo(204800L);
        assertThat(deserialized.getEventVersion()).isEqualTo("1.0");
        assertThat(deserialized.getOccurredAt()).isNotNull();
    }

    @Test
    void metadataExtractedEvent_shouldSerializeAndDeserialize() throws Exception {
        MetadataExtractedEvent original = new MetadataExtractedEvent();
        original.setFileId("file-001");
        original.setFolderId("folder-abc");
        original.setLanguage(Language.KOREAN);
        original.setTitle("한국어 문서");
        original.setDescription("카프카 테스트");
        original.setKeywords(List.of("카프카", "마이크로서비스"));
        original.setCharacterCount(120L);
        original.setPageCount(3);

        String json = mapper.writeValueAsString(original);
        MetadataExtractedEvent deserialized = mapper.readValue(json, MetadataExtractedEvent.class);

        assertThat(deserialized.getLanguage()).isEqualTo(Language.KOREAN);
        assertThat(deserialized.getTitle()).isEqualTo("한국어 문서");
        assertThat(deserialized.getKeywords()).containsExactly("카프카", "마이크로서비스");
        assertThat(deserialized.getCharacterCount()).isEqualTo(120L);
        assertThat(deserialized.getPageCount()).isEqualTo(3);
    }

    @Test
    void metadataTranslatedEvent_shouldSerializeAndDeserialize() throws Exception {
        MetadataTranslatedEvent original = new MetadataTranslatedEvent();
        original.setFileId("file-001");
        original.setSourceLanguage(Language.KOREAN);
        original.setTargetLanguage(Language.GERMAN);
        original.setOriginalTitle("한국어 제목");
        original.setTranslatedTitle("Koreanischer Titel");
        original.setTranslatedKeywords(List.of("Kafka", "Microservice"));

        String json = mapper.writeValueAsString(original);
        MetadataTranslatedEvent deserialized = mapper.readValue(json, MetadataTranslatedEvent.class);

        assertThat(deserialized.getSourceLanguage()).isEqualTo(Language.KOREAN);
        assertThat(deserialized.getTargetLanguage()).isEqualTo(Language.GERMAN);
        assertThat(deserialized.getTranslatedTitle()).isEqualTo("Koreanischer Titel");
        assertThat(deserialized.getTranslatedKeywords()).containsExactly("Kafka", "Microservice");
    }

    @Test
    void processingFailedEvent_shouldSerializeAndDeserialize() throws Exception {
        ProcessingFailedEvent original = new ProcessingFailedEvent();
        original.setFileId("file-999");
        original.setFailedStage("METADATA_EXTRACTION");
        original.setErrorCode("IOException");
        original.setErrorMessage("File corrupted");
        original.setRetryCount(3);

        String json = mapper.writeValueAsString(original);
        ProcessingFailedEvent deserialized = mapper.readValue(json, ProcessingFailedEvent.class);

        assertThat(deserialized.getFailedStage()).isEqualTo("METADATA_EXTRACTION");
        assertThat(deserialized.getErrorCode()).isEqualTo("IOException");
        assertThat(deserialized.getRetryCount()).isEqualTo(3);
    }

    @Test
    void fileType_fromExtension_shouldResolveAllSupportedTypes() {
        assertThat(FileType.fromExtension("report.pdf")).isEqualTo(FileType.PDF);
        assertThat(FileType.fromExtension("data.csv")).isEqualTo(FileType.CSV);
        assertThat(FileType.fromExtension("notes.txt")).isEqualTo(FileType.TXT);
        assertThat(FileType.fromExtension("letter.docx")).isEqualTo(FileType.DOCX);
        assertThat(FileType.fromExtension("photo.jpg")).isEqualTo(FileType.IMAGE);
        assertThat(FileType.fromExtension("photo.PNG")).isEqualTo(FileType.IMAGE);
        assertThat(FileType.fromExtension("unknown.xyz")).isEqualTo(FileType.UNKNOWN);
        assertThat(FileType.fromExtension(null)).isEqualTo(FileType.UNKNOWN);
    }

    @Test
    void language_fromCode_shouldResolveAllLanguages() {
        assertThat(Language.fromCode("en")).isEqualTo(Language.ENGLISH);
        assertThat(Language.fromCode("ko")).isEqualTo(Language.KOREAN);
        assertThat(Language.fromCode("de")).isEqualTo(Language.GERMAN);
        assertThat(Language.fromCode("fr")).isEqualTo(Language.FRENCH);
        assertThat(Language.fromCode("ja")).isEqualTo(Language.JAPANESE);
        assertThat(Language.fromCode("zh")).isEqualTo(Language.CHINESE);
        assertThat(Language.fromCode("xx")).isEqualTo(Language.UNKNOWN);
    }
}
