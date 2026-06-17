package com.docprocessing.upload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record FolderUploadRequest(
        @NotBlank String folderName,
        @NotBlank String uploaderEmail,
        @NotEmpty List<String> filePaths
) {}
