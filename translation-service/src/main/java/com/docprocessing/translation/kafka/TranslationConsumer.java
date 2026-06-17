package com.docprocessing.translation.kafka;

import com.docprocessing.events.MetadataExtractedEvent;
import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.events.ProcessingFailedEvent;
import com.docprocessing.translation.service.TranslationService;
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
public class TranslationConsumer {

    private static final Logger log = LoggerFactory.getLogger(TranslationConsumer.class);
    private static final String METADATA_TRANSLATED_TOPIC = "metadata-translated";
    private static final String PROCESSING_FAILED_TOPIC = "processing-failed";

    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    private final TranslationService translationService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public TranslationConsumer(TranslationService translationService,
                                KafkaTemplate<String, Object> kafkaTemplate) {
        this.translationService = translationService;
        this.kafkaTemplate = kafkaTemplate;
    }

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 3000, multiplier = 2.0),
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltTopicSuffix = ".DLT",
            include = {Exception.class}
    )
    @KafkaListener(
            topics = "metadata-extracted",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, MetadataExtractedEvent> record, Acknowledgment ack) {
        MetadataExtractedEvent event = record.value();

        log.info("Received MetadataExtractedEvent: eventId={} fileId={} language={}",
                event.getEventId(), event.getFileId(), event.getLanguage());

        if (processedEventIds.contains(event.getEventId())) {
            log.warn("Duplicate MetadataExtractedEvent skipped: eventId={}", event.getEventId());
            ack.acknowledge();
            return;
        }

        try {
            MetadataTranslatedEvent translatedEvent = translationService.translate(event);
            kafkaTemplate.send(METADATA_TRANSLATED_TOPIC, event.getFileId(), translatedEvent);
            processedEventIds.add(event.getEventId());
            ack.acknowledge();

        } catch (Exception e) {
            log.error("Translation failed: eventId={} fileId={} error={}",
                    event.getEventId(), event.getFileId(), e.getMessage(), e);
            publishFailureEvent(event, e);
            throw new RuntimeException("Translation failed for fileId: " + event.getFileId(), e);
        }
    }

    private void publishFailureEvent(MetadataExtractedEvent source, Exception e) {
        ProcessingFailedEvent failEvent = new ProcessingFailedEvent();
        failEvent.setFileId(source.getFileId());
        failEvent.setFolderId(source.getFolderId());
        failEvent.setFileName(source.getFileName());
        failEvent.setFailedStage("TRANSLATION");
        failEvent.setErrorMessage(e.getMessage());
        failEvent.setErrorCode(e.getClass().getSimpleName());
        failEvent.setOriginalEventId(source.getEventId());
        kafkaTemplate.send(PROCESSING_FAILED_TOPIC, source.getFileId(), failEvent);
    }
}
