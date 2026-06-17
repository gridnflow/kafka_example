package com.docprocessing.events;

import com.docprocessing.enums.FileType;
import com.docprocessing.enums.Language;

import java.util.List;

public class MetadataExtractedEvent extends BaseEvent {

    private String fileId;
    private String folderId;
    private String fileName;
    private FileType fileType;
    private Language language;
    private String title;
    private String description;
    private List<String> keywords;
    private long characterCount;
    private int pageCount;

    public MetadataExtractedEvent() {
        super();
    }

    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }

    public String getFolderId() { return folderId; }
    public void setFolderId(String folderId) { this.folderId = folderId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public FileType getFileType() { return fileType; }
    public void setFileType(FileType fileType) { this.fileType = fileType; }

    public Language getLanguage() { return language; }
    public void setLanguage(Language language) { this.language = language; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public List<String> getKeywords() { return keywords; }
    public void setKeywords(List<String> keywords) { this.keywords = keywords; }

    public long getCharacterCount() { return characterCount; }
    public void setCharacterCount(long characterCount) { this.characterCount = characterCount; }

    public int getPageCount() { return pageCount; }
    public void setPageCount(int pageCount) { this.pageCount = pageCount; }
}
