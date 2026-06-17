package com.docprocessing.upload;

import com.docprocessing.enums.FileType;
import com.docprocessing.events.FileUploadedEvent;
import com.docprocessing.upload.kafka.FileUploadEventProducer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileUploadEventProducerTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private FileUploadEventProducer producer;

    @BeforeEach
    void setUp() {
        producer = new FileUploadEventProducer(kafkaTemplate, new SimpleMeterRegistry());
    }

    @Test
    void publishFileUploadedEvent_shouldUseFileIdAsPartitionKey() {
        FileUploadedEvent event = new FileUploadedEvent(
                "folder-1", "file-123", "test.pdf", FileType.PDF, "/tmp/test.pdf", 1024L
        );

        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition("file-uploaded", 3), 0, 0, 0, 0, 0
        );
        ProducerRecord<String, Object> record = new ProducerRecord<>("file-uploaded", "file-123", event);
        SendResult<String, Object> sendResult = new SendResult<>(record, metadata);

        when(kafkaTemplate.send(eq("file-uploaded"), eq("file-123"), eq(event)))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        var future = producer.publishFileUploadedEvent(event);

        assertThat(future).isNotNull();
        verify(kafkaTemplate).send("file-uploaded", "file-123", event);
    }

    @Test
    void publishFileUploadedEvent_shouldHandleFailureGracefully() {
        FileUploadedEvent event = new FileUploadedEvent(
                "folder-1", "file-456", "test.docx", FileType.DOCX, "/tmp/test.docx", 2048L
        );

        CompletableFuture<SendResult<String, Object>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka broker unavailable"));

        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(failedFuture);

        var result = producer.publishFileUploadedEvent(event);

        assertThat(result).isCompletedExceptionally();
    }
}
