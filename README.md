# Document Processing Platform (Kafka + Event-Driven Architecture)

An event-driven document processing pipeline built with Spring Boot and Kafka: upload a folder of files, and the system extracts metadata, translates it, stores it in PostgreSQL, and sends a notification — all asynchronously, through a chain of Kafka topics.

## Why this idea

I built this to go deep on event-driven architecture and Kafka in a realistic, multi-service setting rather than a toy single-topic example. A single commit brought in the whole platform, and the repo includes an `ARCHITECTURE.md` written as a set of interview-style Q&A (ordering guarantees, idempotent consumers, DLT handling, rebalancing, scaling to 100k files). That shape — build the system, then rigorously explain every design decision — reflects that this was explicitly a learning project aimed at being able to defend Kafka architecture decisions in an interview, not a product with real users.

## How it works

The platform is a Maven multi-module project with six Spring Boot services plus a Python business service, wired together with Kafka, PostgreSQL, and an observability stack, all orchestrated via `docker-compose.yml`.

**Pipeline:**
1. **upload-service** (8081) exposes `POST /api/v1/upload/folder`, scans a folder with a semaphore-limited async job (Java 21 virtual threads), and publishes a `FileUploadedEvent` per file to the `file-uploaded` topic, keyed by `fileId`.
2. **metadata-extraction-service** (8082) consumes those events, uses Apache Tika to extract metadata and detect language, calls the Python business service for enrichment, and publishes `MetadataExtractedEvent` to `metadata-extracted`.
3. **translation-service** (8083) consumes that, translates metadata via the DeepL API, and publishes `MetadataTranslatedEvent` to `metadata-translated`.
4. **storage-service** (8084) consumes the translated event and upserts it into PostgreSQL (JSONB columns with GIN indexes for keyword search), using a unique `kafka_event_id` constraint for idempotency.
5. **notification-service** (8085) also consumes the translated event and sends an email via SMTP.
6. **api-gateway** (8080) fronts all of the above.

**Key design points** (see `ARCHITECTURE.md` for the full writeup):
- All events for a given file share the same Kafka key (`fileId`), so they land on the same partition and process in strict order across the whole pipeline.
- Producers use `acks=all` + idempotent writers; consumers use manual offset commits, giving at-least-once delivery.
- Failures use Spring Kafka's non-blocking `@RetryableTopic` (retry-1 → retry-2 → Dead Letter Topic) instead of blocking the partition.
- Distributed tracing is wired through OpenTelemetry, with Prometheus + Grafana for metrics and Kafka UI for topic inspection.

## Running it

```bash
docker-compose up --build
```

This brings up Kafka (KRaft mode, no ZooKeeper), PostgreSQL, all six services, Kafka UI (`localhost:8090`), Prometheus (`localhost:9090`), and Grafana (`localhost:3000`). Set `DEEPL_API_KEY` and `MAIL_USERNAME`/`MAIL_PASSWORD` env vars for translation and email to actually work; without them those steps will fail gracefully into the retry/DLT path.
