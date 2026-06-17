package com.docprocessing.upload.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    // 12 partitions for high throughput (10,000+ files)
    // Partition count = expected throughput / single-partition throughput
    // Replication factor 3 for fault tolerance in production

    @Bean
    public NewTopic fileUploadedTopic() {
        return TopicBuilder.name("file-uploaded")
                .partitions(12)
                .replicas(1) // 1 for local dev; set 3 in prod
                .config(TopicConfig.RETENTION_MS_CONFIG, "604800000") // 7 days
                .config(TopicConfig.COMPRESSION_TYPE_CONFIG, "snappy")
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, "1") // 2 in prod
                .build();
    }

    @Bean
    public NewTopic metadataExtractedTopic() {
        return TopicBuilder.name("metadata-extracted")
                .partitions(12)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "604800000")
                .config(TopicConfig.COMPRESSION_TYPE_CONFIG, "snappy")
                .build();
    }

    @Bean
    public NewTopic metadataTranslatedTopic() {
        return TopicBuilder.name("metadata-translated")
                .partitions(12)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "604800000")
                .config(TopicConfig.COMPRESSION_TYPE_CONFIG, "snappy")
                .build();
    }

    @Bean
    public NewTopic processingFailedTopic() {
        return TopicBuilder.name("processing-failed")
                .partitions(3)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "2592000000") // 30 days for failed events
                .build();
    }

    // Dead Letter Topics
    @Bean
    public NewTopic fileUploadedDltTopic() {
        return TopicBuilder.name("file-uploaded.DLT")
                .partitions(3)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "2592000000")
                .build();
    }

    @Bean
    public NewTopic metadataExtractedDltTopic() {
        return TopicBuilder.name("metadata-extracted.DLT")
                .partitions(3)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "2592000000")
                .build();
    }

    @Bean
    public NewTopic metadataTranslatedDltTopic() {
        return TopicBuilder.name("metadata-translated.DLT")
                .partitions(3)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "2592000000")
                .build();
    }

    // Retry Topics for exponential backoff
    @Bean
    public NewTopic fileUploadedRetry1Topic() {
        return TopicBuilder.name("file-uploaded-retry-1")
                .partitions(12)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic fileUploadedRetry2Topic() {
        return TopicBuilder.name("file-uploaded-retry-2")
                .partitions(12)
                .replicas(1)
                .build();
    }
}
