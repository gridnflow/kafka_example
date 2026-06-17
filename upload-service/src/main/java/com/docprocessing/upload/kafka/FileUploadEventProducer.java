package com.docprocessing.upload.kafka;

import com.docprocessing.events.FileUploadedEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
public class FileUploadEventProducer {

    private static final Logger log = LoggerFactory.getLogger(FileUploadEventProducer.class);
    private static final String TOPIC = "file-uploaded";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Counter eventsPublishedCounter;
    private final Counter eventsFailedCounter;
    private final Timer publishTimer;

    public FileUploadEventProducer(KafkaTemplate<String, Object> kafkaTemplate,
                                    MeterRegistry meterRegistry) {
        this.kafkaTemplate = kafkaTemplate;
        this.eventsPublishedCounter = Counter.builder("kafka.events.published")
                .tag("topic", TOPIC)
                .register(meterRegistry);
        this.eventsFailedCounter = Counter.builder("kafka.events.failed")
                .tag("topic", TOPIC)
                .register(meterRegistry);
        this.publishTimer = Timer.builder("kafka.publish.duration")
                .tag("topic", TOPIC)
                .register(meterRegistry);
    }

    /**
     * Publishes a FileUploadedEvent using fileId as the partition key.
     * Using fileId ensures all events for a given file go to the same partition,
     * preserving ordering per file throughout the entire pipeline.
     */
    public CompletableFuture<SendResult<String, Object>> publishFileUploadedEvent(FileUploadedEvent event) {
        return publishTimer.record(() -> {
            log.info("Publishing FileUploadedEvent: eventId={} fileId={} fileName={} folderId={}",
                    event.getEventId(), event.getFileId(), event.getFileName(), event.getFolderId());

            return kafkaTemplate.send(TOPIC, event.getFileId(), event)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            eventsFailedCounter.increment();
                            log.error("Failed to publish FileUploadedEvent: eventId={} fileId={} error={}",
                                    event.getEventId(), event.getFileId(), ex.getMessage(), ex);
                        } else {
                            eventsPublishedCounter.increment();
                            log.info("FileUploadedEvent published successfully: eventId={} fileId={} " +
                                            "partition={} offset={}",
                                    event.getEventId(), event.getFileId(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });
        });
    }
}
