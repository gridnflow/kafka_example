package com.docprocessing.events;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;
import java.util.UUID;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, property = "@type")
public abstract class BaseEvent {

    private String eventId;
    private String eventVersion;

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant occurredAt;

    protected BaseEvent() {
        this.eventId = UUID.randomUUID().toString();
        this.eventVersion = "1.0";
        this.occurredAt = Instant.now();
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getEventVersion() { return eventVersion; }
    public void setEventVersion(String eventVersion) { this.eventVersion = eventVersion; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
