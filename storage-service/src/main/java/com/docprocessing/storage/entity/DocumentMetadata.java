package com.docprocessing.storage.entity;

import com.docprocessing.enums.FileType;
import com.docprocessing.enums.Language;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "document_metadata",
        indexes = {
                @Index(name = "idx_document_metadata_folder_id", columnList = "folder_id"),
                @Index(name = "idx_document_metadata_file_id", columnList = "file_id", unique = true),
                @Index(name = "idx_document_metadata_created_at", columnList = "created_at")
        }
)
public class DocumentMetadata {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "file_id", nullable = false, unique = true)
    private String fileId;

    @Column(name = "folder_id", nullable = false)
    private String folderId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type")
    private FileType fileType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_language")
    private Language sourceLanguage;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_language")
    private Language targetLanguage;

    @Column(name = "original_title")
    private String originalTitle;

    @Column(name = "original_description", columnDefinition = "TEXT")
    private String originalDescription;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "original_keywords", columnDefinition = "jsonb")
    private List<String> originalKeywords;

    @Column(name = "translated_title")
    private String translatedTitle;

    @Column(name = "translated_description", columnDefinition = "TEXT")
    private String translatedDescription;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "translated_keywords", columnDefinition = "jsonb")
    private List<String> translatedKeywords;

    @Column(name = "kafka_event_id", nullable = false)
    private String kafkaEventId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // Getters & Setters
    public UUID getId() { return id; }
    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }
    public String getFolderId() { return folderId; }
    public void setFolderId(String folderId) { this.folderId = folderId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public FileType getFileType() { return fileType; }
    public void setFileType(FileType fileType) { this.fileType = fileType; }
    public Language getSourceLanguage() { return sourceLanguage; }
    public void setSourceLanguage(Language sourceLanguage) { this.sourceLanguage = sourceLanguage; }
    public Language getTargetLanguage() { return targetLanguage; }
    public void setTargetLanguage(Language targetLanguage) { this.targetLanguage = targetLanguage; }
    public String getOriginalTitle() { return originalTitle; }
    public void setOriginalTitle(String originalTitle) { this.originalTitle = originalTitle; }
    public String getOriginalDescription() { return originalDescription; }
    public void setOriginalDescription(String originalDescription) { this.originalDescription = originalDescription; }
    public List<String> getOriginalKeywords() { return originalKeywords; }
    public void setOriginalKeywords(List<String> originalKeywords) { this.originalKeywords = originalKeywords; }
    public String getTranslatedTitle() { return translatedTitle; }
    public void setTranslatedTitle(String translatedTitle) { this.translatedTitle = translatedTitle; }
    public String getTranslatedDescription() { return translatedDescription; }
    public void setTranslatedDescription(String translatedDescription) { this.translatedDescription = translatedDescription; }
    public List<String> getTranslatedKeywords() { return translatedKeywords; }
    public void setTranslatedKeywords(List<String> translatedKeywords) { this.translatedKeywords = translatedKeywords; }
    public String getKafkaEventId() { return kafkaEventId; }
    public void setKafkaEventId(String kafkaEventId) { this.kafkaEventId = kafkaEventId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
