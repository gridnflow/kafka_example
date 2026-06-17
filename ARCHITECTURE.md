# Document Processing Platform — Architecture

## 1. Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                       Document Processing Platform                          │
│                                                                             │
│   User                                                                      │
│    │                                                                         │
│    ▼                                                                         │
│  ┌─────────────────────┐                                                    │
│  │   Upload Service    │  POST /api/v1/upload/folder                        │
│  │   (port 8081)       │                                                    │
│  └────────┬────────────┘                                                    │
│           │  publishes FileUploadedEvent                                    │
│           │  key = fileId  (guarantees ordering per file)                   │
│           ▼                                                                  │
│  ┌─────────────────────────────────────────────────────────────┐            │
│  │                  Kafka Cluster (KRaft)                      │            │
│  │                                                             │            │
│  │  ┌──────────────────┐  ┌──────────────────────┐           │            │
│  │  │  file-uploaded   │  │  metadata-extracted  │           │            │
│  │  │  12 partitions   │  │  12 partitions       │           │            │
│  │  └────────┬─────────┘  └──────────┬───────────┘           │            │
│  │           │                        │                        │            │
│  │  ┌────────▼──────────┐  ┌─────────▼────────────┐          │            │
│  │  │ metadata-extracted│  │  metadata-translated │           │            │
│  │  │ .DLT (dead letter)│  │  .DLT (dead letter)  │           │            │
│  │  └───────────────────┘  └──────────────────────┘           │            │
│  │                                                             │            │
│  │  ┌───────────────────────┐  ┌───────────────────────┐      │            │
│  │  │  metadata-translated  │  │   processing-failed   │      │            │
│  │  │  12 partitions        │  │   3 partitions        │      │            │
│  │  └──────────┬────────────┘  └───────────────────────┘      │            │
│  └─────────────│───────────────────────────────────────────────┘            │
│                │                                                             │
│    ┌───────────┼───────────┐                                                │
│    ▼           ▼           ▼                                                │
│  ┌──────────┐ ┌──────────┐ ┌──────────────────┐                           │
│  │ Metadata │ │Translat. │ │  Storage Service │                           │
│  │Extraction│ │ Service  │ │  (port 8084)     │                           │
│  │(port8082)│ │(port8083)│ │  → PostgreSQL    │                           │
│  └──────────┘ └──────────┘ └──────────────────┘                           │
│                                                                             │
│                             ┌────────────────────┐                         │
│                             │Notification Service │                         │
│                             │   (port 8085)      │                         │
│                             │   → Email (SMTP)   │                         │
│                             └────────────────────┘                         │
│                                                                             │
│  Observability Stack:                                                       │
│  Prometheus (9090) → Grafana (3000)  |  OTel Collector → Traces            │
│  Kafka UI (8080)                                                            │
└─────────────────────────────────────────────────────────────────────────────┘
```

## 2. Kafka Topic Design

| Topic                  | Partitions | Replication | Retention  | Purpose                          |
|------------------------|-----------|-------------|------------|----------------------------------|
| file-uploaded          | 12        | 3 (prod)    | 7 days     | File scan events from Upload     |
| metadata-extracted     | 12        | 3 (prod)    | 7 days     | Extracted metadata events        |
| metadata-translated    | 12        | 3 (prod)    | 7 days     | German-translated metadata       |
| processing-failed      | 3         | 3 (prod)    | 30 days    | All pipeline failures            |
| file-uploaded.DLT      | 3         | 3 (prod)    | 30 days    | Unrecoverable extraction errors  |
| metadata-extracted.DLT | 3         | 3 (prod)    | 30 days    | Unrecoverable translation errors |
| metadata-translated.DLT| 3         | 3 (prod)    | 30 days    | Unrecoverable storage errors     |
| file-uploaded-retry-1  | 12        | 1           | 1 day      | Non-blocking retry tier 1 (2s)   |
| file-uploaded-retry-2  | 12        | 1           | 1 day      | Non-blocking retry tier 2 (4s)   |

**Partition key: always `fileId`**
This ensures all events for a given file land on the same partition across all topics,
preserving strict ordering throughout the entire pipeline.

## 3. Event Flow Diagram

```
FileUploadedEvent
 fileId → Partition N (same partition for all events of this file)
     │
     ├─► metadata-extraction-group consumes
     │        │
     │        ├─► [SUCCESS] MetadataExtractedEvent → metadata-extracted (Partition N)
     │        │
     │        └─► [FAILURE] retry-1 → retry-2 → .DLT + ProcessingFailedEvent
     │
MetadataExtractedEvent (Partition N)
     │
     ├─► translation-group consumes
     │        │
     │        ├─► [SUCCESS] MetadataTranslatedEvent → metadata-translated (Partition N)
     │        │
     │        └─► [FAILURE] retry-1 → retry-2 → .DLT + ProcessingFailedEvent
     │
MetadataTranslatedEvent (Partition N)
     │
     ├─► storage-group consumes → PostgreSQL upsert
     │
     └─► notification-group consumes → Email notification
```

## 4. Package Structure

```
doc-processing-platform/
│
├── common-events/                          # Shared library
│   └── src/main/java/com/docprocessing/
│       ├── events/
│       │   ├── BaseEvent.java              # eventId, eventVersion, occurredAt
│       │   ├── FileUploadedEvent.java
│       │   ├── MetadataExtractedEvent.java
│       │   ├── MetadataTranslatedEvent.java
│       │   └── ProcessingFailedEvent.java
│       └── enums/
│           ├── FileType.java               # PDF, DOCX, TXT, CSV, IMAGE
│           └── Language.java               # EN, KO, FR, ES, IT, ZH, JA, DE
│
├── upload-service/                         # Port 8081
│   └── src/main/java/com/docprocessing/upload/
│       ├── config/
│       │   ├── KafkaProducerConfig.java    # Idempotent producer, batching
│       │   ├── KafkaTopicConfig.java       # Topic + DLT creation
│       │   └── AsyncConfig.java            # Virtual thread executor
│       ├── controller/
│       │   └── UploadController.java       # POST /api/v1/upload/folder
│       ├── kafka/
│       │   └── FileUploadEventProducer.java
│       ├── service/
│       │   └── FolderScanService.java      # Semaphore-limited async scan
│       └── dto/
│           ├── FolderUploadRequest.java
│           └── FolderUploadResponse.java
│
├── metadata-extraction-service/            # Port 8082
│   └── src/main/java/com/docprocessing/metadata/
│       ├── config/
│       │   └── KafkaConsumerConfig.java    # Manual ack, error handler, DLT
│       ├── extractor/
│       │   └── MetadataExtractor.java      # Apache Tika + language detection
│       ├── kafka/
│       │   └── MetadataExtractionConsumer.java  # @RetryableTopic
│       ├── model/
│       │   └── ExtractedMetadata.java
│       └── service/
│           └── MetadataExtractionService.java
│
├── translation-service/                    # Port 8083
│   └── src/main/java/com/docprocessing/translation/
│       ├── client/
│       │   ├── TranslationClient.java      # Interface
│       │   └── DeepLTranslationClient.java # DeepL REST client
│       ├── config/
│       │   └── KafkaConfig.java
│       ├── kafka/
│       │   └── TranslationConsumer.java    # @RetryableTopic
│       └── service/
│           └── TranslationService.java
│
├── storage-service/                        # Port 8084
│   └── src/main/java/com/docprocessing/storage/
│       ├── config/
│       │   └── KafkaConfig.java
│       ├── entity/
│       │   └── DocumentMetadata.java       # JPA entity with JSONB columns
│       ├── kafka/
│       │   └── StorageConsumer.java
│       ├── repository/
│       │   └── DocumentMetadataRepository.java
│       └── service/
│           └── DocumentStorageService.java  # DB-level idempotency
│
├── notification-service/                   # Port 8085
│   └── src/main/java/com/docprocessing/notification/
│       ├── config/
│       │   └── KafkaConfig.java
│       ├── kafka/
│       │   └── NotificationConsumer.java
│       └── service/
│           └── NotificationService.java    # JavaMailSender
│
├── docker-compose.yml
├── prometheus.yml
└── otel-collector-config.yml
```

---

# Interview Questions & Answers

## Q1: Why did you choose Event-Driven Architecture for this use case?

**A:** Three reasons align perfectly here:

1. **Decoupling** — Upload doesn't need to know that translation or storage exists. Each service evolves independently.
2. **Scalability** — When 10,000+ files arrive, the upload service simply emits events into Kafka. Each downstream service scales its consumer group independently based on its own processing speed.
3. **Resilience** — If the Translation Service is down for an hour, events queue in Kafka. Once it restarts, it picks up exactly where it left off. No data loss.

The alternative (synchronous HTTP chain) would mean a single slow translation API call blocks an entire upload thread. With EDA, each stage processes at its own pace.

---

## Q2: How do you guarantee at-least-once delivery?

**A:** Three layers:

1. **Producer side**: `acks=all` + `enable.idempotence=true` + `retries=MAX_INT`. The producer waits for all in-sync replicas to confirm before considering a message sent.
2. **Consumer side**: `enable-auto-commit=false` with `AckMode.MANUAL_IMMEDIATE`. The consumer commits the offset only *after* successfully processing and publishing the downstream event.
3. **Retry topics**: `@RetryableTopic` sends failed messages to retry topics instead of blocking the partition. After exhausting retries, the message goes to the Dead Letter Topic (DLT) for manual inspection.

The contract is: if any stage fails, the message will be retried. This means a message *could* be processed twice (e.g., network error after processing but before commit). That's why we implement idempotency.

---

## Q3: How do you implement idempotent consumers?

**A:** Two complementary approaches:

**In-memory** (MetadataExtractionConsumer, TranslationConsumer, NotificationConsumer):
```java
private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

if (processedEventIds.contains(event.getEventId())) {
    ack.acknowledge(); // skip duplicate
    return;
}
```
This works within a single JVM lifecycle. Survives rebalances but not restarts.

**Database-level** (StorageService) — more durable:
```java
if (repository.existsByKafkaEventId(event.getEventId())) {
    return repository.findByFileId(event.getFileId()).orElseThrow();
}
```
The `kafka_event_id` column has a UNIQUE constraint. Even if a message is consumed twice across restarts, the second `INSERT` violates the constraint and we return the existing record.

In production, the in-memory approach should be replaced by Redis with a short TTL (e.g., 24h), giving durability without permanent storage growth.

---

## Q4: How does event ordering work across topics?

**A:** The partition key is always `fileId`:
```java
kafkaTemplate.send(TOPIC, event.getFileId(), event)
```

Kafka guarantees ordering within a partition. By using the same `fileId` as the key across all topics, all events for file X always land on partition `hash(fileId) % 12`. This means:
- `FileUploadedEvent` for file X → Partition 3
- `MetadataExtractedEvent` for file X → Partition 3
- `MetadataTranslatedEvent` for file X → Partition 3

A single consumer instance handles all events for any given file in strict order. Different files may interleave across partitions — that's fine since they're independent.

---

## Q5: Why use non-blocking retries (@RetryableTopic) instead of blocking retries?

**A:** With blocking retries (the old `SeekToCurrentErrorHandler`), when a message fails:
- The consumer sleeps/retries on the same thread
- That partition is **stalled** — no other messages from that partition are processed
- For 12 partitions × N consumers, you can easily freeze processing for minutes

With `@RetryableTopic` (non-blocking):
- The failed message is published to `topic-retry-1` with a header indicating when to re-process
- The original partition continues processing other messages
- A separate consumer (same group) picks up from the retry topic after the backoff delay

For 10,000+ files, this is critical. One bad file shouldn't delay all others.

---

## Q6: How would you scale this to handle 100,000 files?

**A:** The system is horizontally scalable at every layer:

1. **Partitions**: Currently 12. For 100k files, increase to 24-48 partitions. `num_partitions` determines max parallelism.
2. **Consumer concurrency**: Each service sets `setConcurrency(12)`. Deploy multiple instances with the same group ID — Kafka assigns partitions across all instances.
3. **Upload Service**: Uses Java 21 virtual threads + Semaphore(100) for concurrent publishing. For 100k files, increase the semaphore limit.
4. **Translation Service**: The bottleneck — DeepL API rate-limits. Solutions: request batching (already implemented for keywords), multiple API keys, or local translation model.
5. **Storage Service**: Enable Hibernate batch inserts (`batch_size=50`) and use `UPSERT` to avoid contention.

Theoretical throughput with 48 partitions, 4 instances per service, 10 threads each: 1,920 concurrent extractions. At 50ms/file → ~38,400 files/second.

---

## Q7: How does the Dead Letter Topic (DLT) work in practice?

**A:** When a message exhausts all retry attempts, Spring Kafka's `DeadLetterPublishingRecoverer` automatically publishes it to `{original-topic}.DLT` with additional headers:
- `kafka_dlt-exception-cause-fqcn` — root exception class
- `kafka_dlt-exception-message` — error message
- `kafka_dlt-original-topic` — where it came from
- `kafka_dlt-original-offset` — original offset for debugging

Operations team workflow:
1. Monitor DLT topic via Kafka UI
2. Investigate failed event using headers
3. Fix the root cause (e.g., corrupted file)
4. Replay message back to original topic using a Kafka re-processor or `kafka-consumer-groups.sh --reset-offsets`

We also independently publish `ProcessingFailedEvent` to the `processing-failed` topic, which can trigger alerts in PagerDuty/Slack.

---

## Q8: What is event versioning and how is it implemented?

**A:** Events evolve over time. Breaking changes to event schemas cause consumer failures if not managed.

In our `BaseEvent`:
```java
private String eventVersion = "1.0";
```

Strategies used:

1. **Type header**: `@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)` adds `@type` to the JSON payload. Consumers can route to different handlers by type.
2. **Version field**: Consumers check `event.getEventVersion()` and apply version-specific parsing logic.
3. **Backward-compatible evolution** (preferred): Only add optional fields — never remove or rename. Old consumers ignore unknown fields (Jackson default behavior with `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = false`).
4. **Schema Registry** (production recommendation): Use Confluent Schema Registry with Avro/Protobuf for schema enforcement at the broker level.

---

## Q9: How does OpenTelemetry tracing work across Kafka boundaries?

**A:** Distributed tracing requires propagating trace context across service boundaries. Kafka doesn't natively support HTTP headers, but Spring Kafka + Micrometer handle this automatically:

```yaml
management:
  tracing:
    sampling:
      probability: 1.0
```

When enabled:
1. Upload Service creates a root `Span` with a `traceId`
2. When publishing to Kafka, Spring Kafka injects the trace context into Kafka message headers (`b3` or `traceparent` format)
3. When Metadata Extraction Service consumes, it extracts the trace context and creates a child `Span` with the same `traceId`
4. This chains: Upload → Extract → Translate → Store under one trace

You can then see the full end-to-end latency for processing one file in Jaeger/Zipkin:
```
traceId: abc123
  ├── upload-service: 5ms (produce)
  ├── metadata-extraction-service: 2.3s (Tika parse)
  ├── translation-service: 850ms (DeepL API)
  └── storage-service: 12ms (PostgreSQL insert)
```

---

## Q10: What are the trade-offs of using Apache Tika for metadata extraction?

**A:**

**Pros:**
- Supports 1,000+ file formats out of the box
- Includes language detection via Optimaize
- Extracts embedded metadata (PDF author, DOCX title, EXIF from images)
- Apache-licensed, no API costs

**Cons:**
- Memory-intensive: parsing a 100MB PDF loads much of it into heap
- `tika-parsers-standard-package` is a fat JAR (~150MB), slowing container builds
- Language detection accuracy drops for short texts (<200 chars) or mixed-language documents
- No ML-based keyword extraction — keywords come from document metadata fields, not content analysis

**Production mitigations:**
- Set `-XX:MaxRAMPercentage=75.0` in container JVM flags
- Use multi-stage Docker builds
- For language detection, fall back to a dedicated service (Google Cloud Translation language detection) for unknown results
- Use KeyBERT or spaCy for ML-based keyword extraction as a post-processing step

---

## Q11: Why PostgreSQL over a NoSQL database for storage?

**A:** For translated metadata, PostgreSQL wins on several dimensions:

1. **JSONB columns**: Keywords are stored as JSONB with GIN indexes, enabling queries like "find all documents where `translated_keywords @> '["Datenschutz"]'`" with index support.
2. **ACID transactions**: The `@Transactional` boundary in `DocumentStorageService.store()` ensures the idempotency check and upsert are atomic.
3. **UNIQUE constraint on `kafka_event_id`**: This is the DB-level idempotency guard. A NoSQL `upsert` lacks this constraint enforcement.
4. **JPA + Flyway**: Schema migrations via Flyway ensure repeatable, versioned schema evolution.

A document store (MongoDB) would be preferable if documents themselves (not just metadata) were being stored, or if schema flexibility was critical.

---

## Q12: How do you handle consumer group rebalancing during high-load processing?

**A:** Rebalancing is triggered when consumers join/leave a group, causing temporary processing pause. During rebalancing, all consumers in the group stop and partitions are reassigned.

Mitigation strategies used:

1. **`max.poll.interval.ms`** (via `session.timeout.ms`): We set longer timeouts for translation (60s) vs extraction (30s), reflecting how long each operation takes. If processing exceeds this, Kafka assumes the consumer is dead and triggers rebalance.

2. **`MAX_POLL_RECORDS_CONFIG`**:
   - Translation: 20 records (slow DeepL API calls)
   - Extraction: 50 records
   - Storage: 100 records (fast DB writes)
   
   Setting too high causes `max.poll.interval.ms` timeouts.

3. **`MANUAL_IMMEDIATE` ack mode**: We commit *before* moving to the next record, so if rebalance happens mid-batch, only the in-flight record needs re-processing.

4. **`CooperativeStickyAssignor`** (production recommendation): Minimizes partition movements during rebalance — only partitions that *need* to move are reassigned, avoiding a full stop-the-world rebalance.
