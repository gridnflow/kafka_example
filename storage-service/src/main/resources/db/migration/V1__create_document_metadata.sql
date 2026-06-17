CREATE TABLE document_metadata (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    file_id              VARCHAR(255) NOT NULL UNIQUE,
    folder_id            VARCHAR(255) NOT NULL,
    file_name            VARCHAR(500) NOT NULL,
    file_type            VARCHAR(50),
    source_language      VARCHAR(50),
    target_language      VARCHAR(50),
    original_title       VARCHAR(1000),
    original_description TEXT,
    original_keywords    JSONB,
    translated_title     VARCHAR(1000),
    translated_description TEXT,
    translated_keywords  JSONB,
    kafka_event_id       VARCHAR(255) NOT NULL UNIQUE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ
);

CREATE INDEX idx_document_metadata_folder_id ON document_metadata(folder_id);
CREATE INDEX idx_document_metadata_created_at ON document_metadata(created_at DESC);
CREATE INDEX idx_document_metadata_source_language ON document_metadata(source_language);

-- GIN index for keyword search inside JSONB arrays
CREATE INDEX idx_document_metadata_translated_keywords
    ON document_metadata USING GIN (translated_keywords);
