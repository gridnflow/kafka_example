package com.docprocessing.events;

import com.docprocessing.enums.Language;

import java.util.List;

public class MetadataTranslatedEvent extends BaseEvent {

    private String fileId;
    private String folderId;
    private String fileName;
    private Language sourceLanguage;
    private Language targetLanguage;
    private String translatedTitle;
    private String translatedDescription;
    private List<String> translatedKeywords;
    private String originalTitle;
    private String originalDescription;
    private List<String> originalKeywords;

    public MetadataTranslatedEvent() {
        super();
    }

    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }

    public String getFolderId() { return folderId; }
    public void setFolderId(String folderId) { this.folderId = folderId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public Language getSourceLanguage() { return sourceLanguage; }
    public void setSourceLanguage(Language sourceLanguage) { this.sourceLanguage = sourceLanguage; }

    public Language getTargetLanguage() { return targetLanguage; }
    public void setTargetLanguage(Language targetLanguage) { this.targetLanguage = targetLanguage; }

    public String getTranslatedTitle() { return translatedTitle; }
    public void setTranslatedTitle(String translatedTitle) { this.translatedTitle = translatedTitle; }

    public String getTranslatedDescription() { return translatedDescription; }
    public void setTranslatedDescription(String translatedDescription) { this.translatedDescription = translatedDescription; }

    public List<String> getTranslatedKeywords() { return translatedKeywords; }
    public void setTranslatedKeywords(List<String> translatedKeywords) { this.translatedKeywords = translatedKeywords; }

    public String getOriginalTitle() { return originalTitle; }
    public void setOriginalTitle(String originalTitle) { this.originalTitle = originalTitle; }

    public String getOriginalDescription() { return originalDescription; }
    public void setOriginalDescription(String originalDescription) { this.originalDescription = originalDescription; }

    public List<String> getOriginalKeywords() { return originalKeywords; }
    public void setOriginalKeywords(List<String> originalKeywords) { this.originalKeywords = originalKeywords; }
}
