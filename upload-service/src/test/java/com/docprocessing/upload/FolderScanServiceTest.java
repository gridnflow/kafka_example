package com.docprocessing.upload;

import com.docprocessing.enums.FileType;
import com.docprocessing.events.FileUploadedEvent;
import com.docprocessing.upload.kafka.FileUploadEventProducer;
import com.docprocessing.upload.service.FolderScanService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.SendResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FolderScanServiceTest {

    @Mock
    private FileUploadEventProducer producer;

    private FolderScanService service;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        service = new FolderScanService(producer, new SimpleMeterRegistry());
        RecordMetadata meta = new RecordMetadata(new TopicPartition("file-uploaded", 0), 0, 0, 0, 0, 0);
        ProducerRecord<String, Object> rec = new ProducerRecord<>("file-uploaded", "key", new Object());
        when(producer.publishFileUploadedEvent(any()))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<>(rec, meta)));
    }

    @Test
    void publishFromFilePaths_shouldPublishOneEventPerFile() {
        List<String> paths = List.of("/tmp/a.pdf", "/tmp/b.docx", "/tmp/c.txt");

        int count = service.publishFromFilePaths("folder-1", paths);

        assertThat(count).isEqualTo(3);
        verify(producer, times(3)).publishFileUploadedEvent(any(FileUploadedEvent.class));
    }

    @Test
    void publishFromFilePaths_shouldDetectFileTypesCorrectly() {
        ArgumentCaptor<FileUploadedEvent> captor = ArgumentCaptor.forClass(FileUploadedEvent.class);

        service.publishFromFilePaths("folder-1", List.of(
                "/tmp/doc.pdf", "/tmp/sheet.csv", "/tmp/img.png", "/tmp/word.docx", "/tmp/note.txt"
        ));

        verify(producer, times(5)).publishFileUploadedEvent(captor.capture());

        List<FileUploadedEvent> events = captor.getAllValues();
        assertThat(events).extracting(FileUploadedEvent::getFileType)
                .containsExactlyInAnyOrder(
                        FileType.PDF, FileType.CSV, FileType.IMAGE, FileType.DOCX, FileType.TXT
                );
    }

    @Test
    void publishFromFilePaths_shouldSetFolderIdOnAllEvents() {
        ArgumentCaptor<FileUploadedEvent> captor = ArgumentCaptor.forClass(FileUploadedEvent.class);
        String folderId = "folder-xyz";

        service.publishFromFilePaths(folderId, List.of("/tmp/a.pdf", "/tmp/b.txt"));

        verify(producer, times(2)).publishFileUploadedEvent(captor.capture());
        assertThat(captor.getAllValues())
                .allMatch(e -> folderId.equals(e.getFolderId()));
    }

    @Test
    void publishFromFilePaths_shouldGenerateUniqueFileIds() {
        ArgumentCaptor<FileUploadedEvent> captor = ArgumentCaptor.forClass(FileUploadedEvent.class);

        service.publishFromFilePaths("folder-1", List.of("/tmp/a.pdf", "/tmp/b.pdf", "/tmp/c.pdf"));

        verify(producer, times(3)).publishFileUploadedEvent(captor.capture());
        List<String> fileIds = captor.getAllValues().stream()
                .map(FileUploadedEvent::getFileId).toList();

        // All fileIds must be unique
        assertThat(fileIds).doesNotHaveDuplicates();
    }

    @Test
    void scanAndPublishEvents_shouldScanRealFilesFromDisk() throws IOException {
        Files.writeString(tempDir.resolve("report.pdf"), "dummy pdf content");
        Files.writeString(tempDir.resolve("data.csv"), "a,b,c");
        Files.createDirectory(tempDir.resolve("subdir"));
        Files.writeString(tempDir.resolve("subdir").resolve("nested.txt"), "nested file");

        service.scanAndPublishEvents("folder-scan-test", tempDir.toString()).join();

        // 3 files total (including nested)
        verify(producer, times(3)).publishFileUploadedEvent(any());
    }
}
