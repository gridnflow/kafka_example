package com.docprocessing.events;

import com.docprocessing.enums.FileType;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public class FileUploadedEvent extends BaseEvent {

    private String folderId;
    private String fileId;
    private String fileName;
    private FileType fileType;
    private String fileLocation;
    private long fileSizeBytes;

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant uploadedAt;

    public FileUploadedEvent() {
        super();
        this.uploadedAt = Instant.now();
    }

    public FileUploadedEvent(String folderId, String fileId, String fileName,
                              FileType fileType, String fileLocation, long fileSizeBytes) {
        super();
        this.folderId = folderId;
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileType = fileType;
        this.fileLocation = fileLocation;
        this.fileSizeBytes = fileSizeBytes;
        this.uploadedAt = Instant.now();
    }

    public String getFolderId() { return folderId; }
    public void setFolderId(String folderId) { this.folderId = folderId; }

    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public FileType getFileType() { return fileType; }
    public void setFileType(FileType fileType) { this.fileType = fileType; }

    public String getFileLocation() { return fileLocation; }
    public void setFileLocation(String fileLocation) { this.fileLocation = fileLocation; }

    public long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public Instant getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Instant uploadedAt) { this.uploadedAt = uploadedAt; }
}
