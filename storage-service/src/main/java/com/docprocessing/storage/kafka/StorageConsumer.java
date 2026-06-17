package com.docprocessing.storage.kafka;

import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.events.ProcessingFailedEvent;
import com.docprocessing.storage.service.DocumentStorageService;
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

@Component
public class StorageConsumer {

    private static final Logger log = LoggerFactory.getLogger(StorageConsumer.class);

    private final DocumentStorageService storageService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public StorageConsumer(DocumentStorageService storageService,
                            KafkaTemplate<String, Object> kafkaTemplate) {
        this.storageService = storageService;
        this.kafkaTemplate = kafkaTemplate;
    }

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 2000, multiplier = 2.0),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = ".DLT",
            include = {Exception.class}
    )
    @KafkaListener(
            topics = "metadata-translated",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, MetadataTranslatedEvent> record, Acknowledgment ack) {
        MetadataTranslatedEvent event = record.value();

        log.info("Received MetadataTranslatedEvent: eventId={} fileId={} targetLanguage={}",
                event.getEventId(), event.getFileId(), event.getTargetLanguage());

        try {
            storageService.store(event);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Storage failed: eventId={} fileId={} error={}",
                    event.getEventId(), event.getFileId(), e.getMessage(), e);
            publishFailureEvent(event, e);
            throw new RuntimeException("Storage failed for fileId: " + event.getFileId(), e);
        }
    }

    private void publishFailureEvent(MetadataTranslatedEvent source, Exception e) {
        ProcessingFailedEvent failEvent = new ProcessingFailedEvent();
        failEvent.setFileId(source.getFileId());
        failEvent.setFolderId(source.getFolderId());
        failEvent.setFileName(source.getFileName());
        failEvent.setFailedStage("STORAGE");
        failEvent.setErrorMessage(e.getMessage());
        failEvent.setErrorCode(e.getClass().getSimpleName());
        failEvent.setOriginalEventId(source.getEventId());
        kafkaTemplate.send("processing-failed", source.getFileId(), failEvent);
    }
}
