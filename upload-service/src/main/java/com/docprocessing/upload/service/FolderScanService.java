package com.docprocessing.upload.service;

import com.docprocessing.enums.FileType;
import com.docprocessing.events.FileUploadedEvent;
import com.docprocessing.upload.kafka.FileUploadEventProducer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

@Service
public class FolderScanService {

    private static final Logger log = LoggerFactory.getLogger(FolderScanService.class);

    // Rate-limit concurrent Kafka publishes to avoid overwhelming the broker
    private static final int MAX_CONCURRENT_PUBLISHES = 100;
    private final Semaphore publishSemaphore = new Semaphore(MAX_CONCURRENT_PUBLISHES);

    private final FileUploadEventProducer producer;
    private final Timer scanTimer;

    public FolderScanService(FileUploadEventProducer producer, MeterRegistry meterRegistry) {
        this.producer = producer;
        this.scanTimer = Timer.builder("folder.scan.duration")
                .register(meterRegistry);
    }

    /**
     * Scans a folder and publishes one FileUploadedEvent per file.
     * Uses virtual threads (Java 21) for high-throughput async publishing.
     * The Semaphore prevents memory pressure when processing 10,000+ files.
     */
    @Async("virtualThreadExecutor")
    public CompletableFuture<Integer> scanAndPublishEvents(String folderId, String folderPath) {
        return scanTimer.record(() -> {
            log.info("Starting folder scan: folderId={} path={}", folderId, folderPath);
            AtomicInteger publishedCount = new AtomicInteger(0);
            List<CompletableFuture<?>> futures = new ArrayList<>();

            try (Stream<Path> paths = Files.walk(Path.of(folderPath))) {
                paths.filter(Files::isRegularFile)
                        .forEach(filePath -> {
                            try {
                                publishSemaphore.acquire();
                                File file = filePath.toFile();
                                String fileId = UUID.randomUUID().toString();
                                FileType fileType = FileType.fromExtension(file.getName());

                                FileUploadedEvent event = new FileUploadedEvent(
                                        folderId,
                                        fileId,
                                        file.getName(),
                                        fileType,
                                        filePath.toAbsolutePath().toString(),
                                        file.length()
                                );

                                CompletableFuture<?> future = producer.publishFileUploadedEvent(event)
                                        .whenComplete((r, ex) -> {
                                            publishSemaphore.release();
                                            if (ex == null) {
                                                publishedCount.incrementAndGet();
                                            }
                                        });
                                futures.add(future);

                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                log.error("Interrupted while acquiring semaphore for file: {}", filePath);
                            }
                        });
            } catch (IOException e) {
                log.error("Failed to scan folder: folderId={} path={}", folderId, folderPath, e);
            }

            // Wait for all publishes to complete
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            log.info("Folder scan complete: folderId={} filesPublished={}", folderId, publishedCount.get());
            return CompletableFuture.completedFuture(publishedCount.get());
        });
    }

    /**
     * Handles virtual list of file paths (for API-driven uploads without filesystem access).
     */
    public int publishFromFilePaths(String folderId, List<String> filePaths) {
        AtomicInteger count = new AtomicInteger(0);
        List<CompletableFuture<?>> futures = new ArrayList<>();

        for (String filePath : filePaths) {
            String fileId = UUID.randomUUID().toString();
            String fileName = Path.of(filePath).getFileName().toString();
            FileType fileType = FileType.fromExtension(fileName);

            FileUploadedEvent event = new FileUploadedEvent(
                    folderId, fileId, fileName, fileType, filePath, 0L
            );

            futures.add(producer.publishFileUploadedEvent(event)
                    .whenComplete((r, ex) -> {
                        if (ex == null) count.incrementAndGet();
                    }));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        return count.get();
    }
}
