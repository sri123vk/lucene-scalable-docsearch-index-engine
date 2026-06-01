# Scalable System Design

## Project Framing

This project starts as a traditional Apache Lucene inverted-index system and evolves into an AI-native retrieval platform.

Core problem:

- Documents are large.
- Document count can grow to millions.
- Indexing must support both historical backfill and continuous updates.
- Search must be fast, filterable, explainable, and later suitable for RAG.

## Target Architecture

```text
                       +-------------------+
                       |   Document Store  |
                       | Local / S3 later  |
                       +---------+---------+
                                 |
                    +------------+------------+
                    |                         |
                    v                         v
            Batch Backfill Scanner     Streaming Event Source
            list all documents         file/S3 create-update-delete
                    |                         |
                    v                         v
              Work Partitions           Queue: SQS/Kafka
                    |                         |
                    +------------+------------+
                                 |
                                 v
                    +-------------------------+
                    | Indexing Worker Fleet   |
                    | multithreaded per node  |
                    +-----------+-------------+
                                |
        +-----------------------+-----------------------+
        |                       |                       |
        v                       v                       v
 Streaming Extraction     Metadata Normalizer     NLP/RAG later
 Tika -> temp text        doc_id, ACL, type       chunks, entities,
 no full body string      version, timestamps     embeddings
        |                       |                       |
        +-----------------------+-----------------------+
                                |
                                v
                    +-------------------------+
                    | Lucene Index Shards     |
                    | BM25 inverted index     |
                    +-----------+-------------+
                                |
                                v
                    +-------------------------+
                    | Search API              |
                    | query, filter, top K    |
                    +-------------------------+
```

## Components To Build

### 1. Document Source Layer

Current:

- Local folder source.

Next:

- S3 batch scanner using `ListObjectsV2`.
- S3 event adapter from S3 Event Notification.
- Version-aware document IDs.

Important design:

```text
doc_id = hash(source_type + bucket/path + object_key/path)
version = etag or S3 versionId or lastModified
```

The index is a derived structure. The document store remains the source of truth.

### 2. Batch Backfill

Batch indexing is used for initial loading or full re-indexing.

Techniques:

- Partition work by prefix, tenant, hash range, or time window.
- Use bounded thread pools.
- Commit every N documents or T seconds.
- Track checkpoint progress.
- Resume from the last completed partition after failure.

Current implementation:

- `DocumentIndexService.indexLocalFolder`.
- Worker thread pool.
- Batch commit by configured document count.
- `PartitionedBatchIndexService` for 1M-document style backfills.
- Hash partitioning by stable document path.
- Job status with total, indexed, failed, docs/sec, and per-partition progress.

### 3. Streaming Updates

Streaming handles new, updated, and deleted documents.

Current implementation:

- In-memory queue.
- Background consumers.
- Batched commits by event count or time interval.

Production implementation:

```text
S3 Event -> SQS/Kafka -> StreamingIndexService -> Lucene IndexWriter
```

Event types:

```json
{ "type": "UPSERT", "bucket": "docs", "key": "policy/a.pdf", "version": "v17" }
{ "type": "DELETE", "bucket": "docs", "key": "policy/a.pdf" }
```

Reliability rules:

- Ack queue messages only after indexing succeeds.
- Retry transient failures.
- Send poison documents to DLQ.
- Make duplicate events safe with stable `doc_id`.
- Ignore stale updates when a newer version is already indexed.

### 4. Streaming Extraction

Large documents should not be loaded as one giant string.

Current implementation:

```text
source document -> Tika parser -> temp extracted text file -> Lucene TextField(Reader)
```

Benefits:

- Lower heap pressure.
- Better for large PDFs and compliance manuals.
- Enables future chunking without storing full body in memory.

Further improvement:

- Stream extracted text into chunk files.
- Index chunk documents while parsing.
- Apply OCR only when text extraction quality is low.

### 5. Metadata Store

Add a database table to track indexing state.

Current implementation:

- Local H2 metadata database at `./data/metadata/search-metadata`.
- Persistent indexing job records.
- Persistent partition checkpoint records.
- Persistent document status, shard assignment, failure count, and failure reason.
- Metadata endpoints for summary and recent document status.

Recommended options:

- PostgreSQL for relational querying and project demos.
- DynamoDB for AWS-native high-scale metadata.

Schema:

```text
document_id
source_uri
version
content_type
tenant_id
acl_hash
index_status
shard_id
last_seen_at
indexed_at
failure_count
failure_reason
```

Use this for:

- incremental indexing
- retries
- audit trail
- stale event detection
- index rebuilds

### 6. Sharding

One Lucene index is not enough for very large scale.

Recommended sharding:

```text
shard_id = hash(tenant_id + doc_id) % num_shards
```

Search flow:

```text
query -> shard router -> parallel shard searches -> merge top K -> response
```

For compliance documents, tenant and ACL filters must be applied before returning results.

### 7. Search API

Current:

- keyword search over `file_name` and `body`.
- near-real-time reader refresh using Lucene `SearcherManager`.

Add:

- content type filters
- tenant filters
- date range filters
- phrase queries
- boolean queries
- highlighting
- pagination/search-after
- explain score endpoint

### 8. Backpressure

Backpressure prevents the system from accepting more work than it can process.

Techniques:

- bounded queue capacity
- max in-flight documents
- separate extraction and indexing pools
- pause SQS/Kafka consumption when queue is full
- reject or delay low-priority reindex jobs
- metrics-based autoscaling

### 9. Observability

Metrics:

- documents indexed per second
- extraction latency
- indexing latency
- commit latency
- queue lag
- failed documents
- DLQ size
- average document size
- search p50/p95/p99 latency
- zero-result query rate

Logs:

- document ID
- source URI
- event type
- version
- shard ID
- failure reason

Tracing:

```text
ingest event -> extract -> map -> index -> commit -> searchable
```

### 10. AI/NLP/RAG Upgrade

After Phase 1 works, add AI as required functionality.

Pipeline:

```text
extracted text -> semantic chunks -> NLP enrichment -> embeddings -> hybrid retrieval -> reranking -> RAG
```

NLP fields:

- entities
- keyphrases
- document class
- compliance domain
- risk labels
- PII flags
- summary

Hybrid retrieval:

```text
final_score = BM25 + vector similarity + reranker score
```

RAG response:

- answer
- citations
- page/chunk references
- confidence
- retrieved evidence

## Best Technologies

Phase 1:

- Java 17
- Spring Boot
- Apache Lucene
- Apache Tika
- local filesystem

Phase 2:

- Amazon S3
- SQS or Kafka
- PostgreSQL or DynamoDB
- Redis for query/result cache
- Prometheus/Grafana or CloudWatch

Phase 3:

- Lucene vectors or OpenSearch k-NN
- embedding model
- reranker model
- LLM for RAG
- optional knowledge graph for entities and relationships

## Demo Story

1. Generate 20-page compliance documents.
2. Run multithreaded batch indexing.
3. Search compliance terms with BM25.
4. Enqueue streaming updates and deletes.
5. Show batch commit and queue status.
6. Add chunking and NLP enrichment.
7. Add embeddings and RAG answers with citations.

## GPU Acceleration Boundary

The traditional Lucene layer should remain CPU based. Lucene indexing, BM25 scoring, segment management, and metadata checkpointing are dominated by text analysis, disk I/O, and index data structures rather than dense tensor computation.

GPU acceleration belongs in the future AI enrichment layer:

```text
extracted text -> chunks -> GPU embedding workers -> vector index
extracted pages -> GPU OCR workers -> searchable text
top BM25 hits -> GPU reranker -> final top K evidence
```

This separation keeps the first system defensible as a search infrastructure project and gives the next repository a clear GPU story for transformer inference, OCR, classification, and reranking.
