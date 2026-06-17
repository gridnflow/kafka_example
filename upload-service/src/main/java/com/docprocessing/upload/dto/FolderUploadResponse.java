package com.docprocessing.upload.dto;

import java.time.Instant;

public record FolderUploadResponse(
        String folderId,
        String folderName,
        int totalFiles,
        int eventsPublished,
        Instant processedAt,
        String status
) {}
