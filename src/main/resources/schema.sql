CREATE TABLE IF NOT EXISTS indexing_jobs (
    job_id VARCHAR(64) PRIMARY KEY,
    state VARCHAR(32) NOT NULL,
    root_path VARCHAR(2048) NOT NULL,
    partitions INT NOT NULL,
    total_documents INT NOT NULL DEFAULT 0,
    indexed INT NOT NULL DEFAULT 0,
    failed INT NOT NULL DEFAULT 0,
    failure_reason VARCHAR(4096),
    submitted_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS indexing_partitions (
    job_id VARCHAR(64) NOT NULL,
    partition_id INT NOT NULL,
    total_documents INT NOT NULL DEFAULT 0,
    indexed INT NOT NULL DEFAULT 0,
    failed INT NOT NULL DEFAULT 0,
    last_doc_id VARCHAR(2048),
    updated_at TIMESTAMP NOT NULL,
    PRIMARY KEY (job_id, partition_id)
);

CREATE TABLE IF NOT EXISTS document_index_metadata (
    doc_id VARCHAR(2048) PRIMARY KEY,
    source_uri VARCHAR(2048) NOT NULL,
    content_type VARCHAR(256),
    shard_id INT NOT NULL,
    index_status VARCHAR(32) NOT NULL,
    indexed_at TIMESTAMP,
    last_seen_at TIMESTAMP NOT NULL,
    failure_count INT NOT NULL DEFAULT 0,
    failure_reason VARCHAR(4096)
);

CREATE INDEX IF NOT EXISTS idx_document_index_status
    ON document_index_metadata(index_status);

CREATE INDEX IF NOT EXISTS idx_document_shard
    ON document_index_metadata(shard_id);
