package com.docprocessing.metadata.kafka;

import com.docprocessing.events.FileUploadedEvent;
import com.docprocessing.events.MetadataExtractedEvent;
import com.docprocessing.events.ProcessingFailedEvent;
import com.docprocessing.metadata.service.MetadataExtractionService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MetadataExtractionConsumer {

    private static final Logger log = LoggerFactory.getLogger(MetadataExtractionConsumer.class);
    private static final String METADATA_EXTRACTED_TOPIC = "metadata-extracted";
    private static final String PROCESSING_FAILED_TOPIC = "processing-failed";

    // Idempotency store: tracks processed eventIds to prevent duplicate processing.
    // In production, replace with Redis or a DB table for durability across restarts.
    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    private final MetadataExtractionService extractionService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Counter duplicateCounter;

    public MetadataExtractionConsumer(MetadataExtractionService extractionService,
                                       KafkaTemplate<String, Object> kafkaTemplate,
                                       MeterRegistry meterRegistry) {
        this.extractionService = extractionService;
        this.kafkaTemplate = kafkaTemplate;
        this.duplicateCounter = Counter.builder("kafka.consumer.duplicates")
                .tag("consumer", "metadata-extraction")
                .register(meterRegistry);
    }

    /**
     * @RetryableTopic configures non-blocking retries using separate retry topics.
     * This avoids blocking the partition during retries — critical for throughput.
     *
     * Retry flow: file-uploaded → file-uploaded-retry-1 (2s) → file-uploaded-retry-2 (4s) → file-uploaded.DLT
     */
    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 2000, multiplier = 2.0),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = ".DLT",
            include = {Exception.class}
    )
    @KafkaListener(
            topics = "file-uploaded",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, FileUploadedEvent> record, Acknowledgment ack) {
        FileUploadedEvent event = record.value();

        log.info("Received FileUploadedEvent: eventId={} fileId={} partition={} offset={}",
                event.getEventId(), event.getFileId(), record.partition(), record.offset());

        // Idempotency check — skip already-processed events
        if (processedEventIds.contains(event.getEventId())) {
            log.warn("Duplicate event detected, skipping: eventId={}", event.getEventId());
            duplicateCounter.increment();
            ack.acknowledge();
            return;
        }

        try {
            MetadataExtractedEvent extractedEvent = extractionService.extract(event);
            kafkaTemplate.send(METADATA_EXTRACTED_TOPIC, event.getFileId(), extractedEvent);
            processedEventIds.add(event.getEventId());
            ack.acknowledge();

        } catch (Exception e) {
            log.error("Failed to extract metadata: eventId={} fileId={} error={}",
                    event.getEventId(), event.getFileId(), e.getMessage(), e);
            publishFailureEvent(event, e);
            // Re-throw so @RetryableTopic can retry
            throw new RuntimeException("Metadata extraction failed for fileId: " + event.getFileId(), e);
        }
    }

    private void publishFailureEvent(FileUploadedEvent source, Exception e) {
        ProcessingFailedEvent failEvent = new ProcessingFailedEvent();
        failEvent.setFileId(source.getFileId());
        failEvent.setFolderId(source.getFolderId());
        failEvent.setFileName(source.getFileName());
        failEvent.setFailedStage("METADATA_EXTRACTION");
        failEvent.setErrorMessage(e.getMessage());
        failEvent.setErrorCode(e.getClass().getSimpleName());
        failEvent.setOriginalEventId(source.getEventId());
        kafkaTemplate.send(PROCESSING_FAILED_TOPIC, source.getFileId(), failEvent);
    }
}
