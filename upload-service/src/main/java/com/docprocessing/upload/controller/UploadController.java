package com.docprocessing.upload.controller;

import com.docprocessing.upload.dto.FolderUploadRequest;
import com.docprocessing.upload.dto.FolderUploadResponse;
import com.docprocessing.upload.service.FolderScanService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/upload")
public class UploadController {

    private static final Logger log = LoggerFactory.getLogger(UploadController.class);

    private final FolderScanService folderScanService;

    public UploadController(FolderScanService folderScanService) {
        this.folderScanService = folderScanService;
    }

    /**
     * Accepts a list of file paths (for internal/service-to-service calls).
     * In production, this would accept multipart uploads and store to S3/GCS first.
     */
    @PostMapping("/folder")
    public ResponseEntity<FolderUploadResponse> uploadFolder(
            @Valid @RequestBody FolderUploadRequest request) {

        String folderId = UUID.randomUUID().toString();
        log.info("Received folder upload: folderId={} folderName={} files={}",
                folderId, request.folderName(), request.filePaths().size());

        int published = folderScanService.publishFromFilePaths(folderId, request.filePaths());

        return ResponseEntity.accepted().body(new FolderUploadResponse(
                folderId,
                request.folderName(),
                request.filePaths().size(),
                published,
                Instant.now(),
                "PROCESSING"
        ));
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Upload Service is running");
    }
}
