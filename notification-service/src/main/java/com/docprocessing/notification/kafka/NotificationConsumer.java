package com.docprocessing.notification.kafka;

import com.docprocessing.events.MetadataTranslatedEvent;
import com.docprocessing.notification.service.NotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);

    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    private final NotificationService notificationService;

    @Value("${notification.default-recipient:admin@docprocessing.com}")
    private String defaultRecipient;

    public NotificationConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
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

        log.info("Received MetadataTranslatedEvent for notification: eventId={} fileId={}",
                event.getEventId(), event.getFileId());

        if (processedEventIds.contains(event.getEventId())) {
            log.warn("Duplicate notification event skipped: eventId={}", event.getEventId());
            ack.acknowledge();
            return;
        }

        try {
            notificationService.notifyProcessingComplete(event, defaultRecipient);
            processedEventIds.add(event.getEventId());
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Notification failed: eventId={} fileId={}", event.getEventId(), event.getFileId(), e);
            throw new RuntimeException("Notification failed for fileId: " + event.getFileId(), e);
        }
    }
}
