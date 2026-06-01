# Lucene Scalable DocSearch Index Engine

Lucene Scalable DocSearch Index Engine is a traditional information retrieval system built with Apache Lucene, Apache Tika, and Spring Boot. The project focuses on the engineering foundations required to index and search large document collections with strong attention to scalability, reliability, observability, and system design.

This repository intentionally implements the classical search layer first. A separate repository will later extend the platform with NLP, ML, RAG, and knowledge graph components.

## 1. Research Motivation

Enterprise document repositories often contain contracts, compliance manuals, security policies, financial controls, model governance documents, and operational procedures. These documents are large, heterogeneous, and frequently updated. A simple single threaded indexer can work for a small folder, but it fails when the corpus grows to hundreds of thousands or millions of documents.

This project studies the core search infrastructure problem:

How can a document search engine ingest large document collections, extract text safely, build Lucene inverted indexes, accept incremental updates, route documents across physical shards, persist indexing metadata, and expose search results with predictable behavior?

The current implementation answers that question through a traditional Lucene architecture before introducing semantic retrieval in a future system.

## 2. System Capabilities

| Capability | Implementation |
| :-- | :-- |
| Text extraction | Apache Tika parser pipeline |
| Large document handling | Extracted text is streamed to temporary files and indexed through a Reader |
| Ranking | Apache Lucene BM25 |
| Batch ingestion | Multithreaded local folder indexing |
| Large backfill design | Hash partitioned batch jobs with job status |
| Streaming updates | In memory streaming queue with background consumers |
| Commit strategy | Batched Lucene commits by document count or event count |
| Physical scaling | Multiple Lucene shard directories |
| Query serving | Fan out search across shards with top K merge |
| Query parallelism | Configurable parallel shard search executor |
| Freshness | Lucene SearcherManager based near real time refresh |
| Commit efficiency | Dirty shard tracking avoids unnecessary shard commits |
| Metadata durability | H2 metadata store for job, partition, and document status |
| Failure tracking | Failed document metadata includes failure count and reason |
| Demo corpus | Generated compliance documents with 20 page sections each |

## 3. Architecture

```text
Local Documents
        |
        v
Apache Tika Extraction
        |
        v
Temporary Extracted Text
        |
        v
Multithreaded Indexing Workers
        |
        v
Shard Router
        |
        v
Lucene Shard 0   Lucene Shard 1   Lucene Shard N
        |
        v
Fan Out Search API
        |
        v
Merged BM25 Results
```

The metadata path runs beside the indexing path:

```text
Indexing Job
        |
        v
Partition Checkpoints
        |
        v
Document Status Records
        |
        v
Persistent Metadata Store
```

## 4. Evidence From Local Execution

### 4.1 Partitioned Batch Indexing

![Partitioned batch indexing](docs/screenshots/01-partitioned-batch-indexing.svg)

### 4.2 Physical Lucene Shards

![Sharded index statistics](docs/screenshots/02-sharded-index-stats.svg)

### 4.3 Persistent Metadata

![Persistent metadata](docs/screenshots/03-persistent-metadata.svg)

### 4.4 Search Results

![Search results](docs/screenshots/04-search-results.svg)

## 5. Scalability Design

### 5.1 One Million Document Readiness

The system avoids treating a large corpus as one monolithic indexing task. A large backfill is decomposed into partitions:

```text
document_id_hash mod partition_count
```

Each partition can be processed independently by a bounded worker pool. This allows the system to expose progress, isolate failures, and resume from known checkpoints in a production version.

### 5.2 Physical Sharding

Documents are routed to physical Lucene shard directories:

```text
shard_id = hash(doc_id) mod shard_count
```

Each shard owns its own Lucene writer and searcher manager. Query execution fans out across shards and merges the highest scoring results.

### 5.3 Batched Commits

The system does not commit after every document. Commits are batched to reduce expensive disk synchronization and segment churn. This is important for high throughput indexing.

The implementation also tracks dirty shards. When a commit is requested, only shards that received writes are committed and refreshed. This avoids unnecessary filesystem synchronization across idle shard directories.

### 5.4 Parallel Fan Out Search

Search is executed across shards through a bounded executor. This improves latency as shard count grows because shard queries can run concurrently and the coordinator only performs the final top K merge.

### 5.5 Streaming Extraction

The indexer does not keep the full document body in memory as one large string. Apache Tika writes extracted text to a temporary file, and Lucene indexes that content through a Reader. This reduces heap pressure for large compliance documents, PDFs, and office files.

### 5.6 Persistent Metadata

The metadata database tracks:

| Entity | Purpose |
| :-- | :-- |
| Indexing job | Overall state, totals, failures, timestamps |
| Partition checkpoint | Per partition totals, indexed count, failed count, last document |
| Document metadata | Document ID, source URI, content type, shard ID, status, failure reason |

This is the basis for crash recovery, auditability, stale event detection, and production reindexing.

## 6. API Surface

### 6.1 Start the Service

```bash
./gradlew bootRun
```

### 6.2 Generate the Compliance Corpus

```bash
python3 scripts/generate_compliance_docs.py
```

### 6.3 Run a Partitioned Backfill

```bash
curl -X POST 'http://localhost:8080/api/index/local-partitioned?path=/Users/srimathiravisankar/searchapi/sample-docs/compliance&partitions=8'
```

### 6.4 Check Batch Jobs

```bash
curl 'http://localhost:8080/api/index/jobs'
```

### 6.5 Search

```bash
curl 'http://localhost:8080/api/search?q=policy%20requirement&limit=3'
```

### 6.6 Check Shard Statistics

```bash
curl 'http://localhost:8080/api/stats/index'
```

### 6.7 Check Persistent Metadata

```bash
curl 'http://localhost:8080/api/metadata/summary'
curl 'http://localhost:8080/api/metadata/documents?limit=10'
```

### 6.8 Enqueue a Streaming Update

```bash
curl -X POST 'http://localhost:8080/api/index/stream/local-file?path=/Users/srimathiravisankar/searchapi/sample-docs/compliance/ai-governance-model-risk-policy.txt'
```

### 6.9 Check Streaming Queue Status

```bash
curl 'http://localhost:8080/api/index/stream/status'
```

## 7. Important Files

| Path | Role |
| :-- | :-- |
| `DocumentExtractor` | Tika extraction with temporary text files |
| `DocumentIndexService` | Core Lucene indexing operations |
| `PartitionedBatchIndexService` | Large backfill partitioning and progress tracking |
| `StreamingIndexService` | Streaming update queue and background consumers |
| `ShardedLuceneIndex` | Physical shard creation, routing, commit coordination |
| `LuceneSearchService` | Fan out BM25 search across shards |
| `IndexMetadataRepository` | Persistent job, partition, and document metadata |
| `schema.sql` | Metadata database schema |
| `scripts/generate_compliance_docs.py` | Reproducible compliance corpus generator |

## 8. Configuration

Default settings are defined in `src/main/resources/application.yml`.

| Setting | Meaning |
| :-- | :-- |
| `search.index-path` | Root directory for Lucene shard data |
| `search.shard-count` | Number of physical Lucene shards |
| `search.extraction-temp-path` | Temporary extracted text directory |
| `search.query.max-parallel-shard-searches` | Maximum concurrent shard searches |
| `search.batch.threads` | Worker threads for batch indexing |
| `search.batch.commit-every-documents` | Batch commit threshold |
| `search.batch.max-concurrent-jobs` | Concurrent backfill job limit |
| `search.batch.default-partitions` | Default partition count for large jobs |
| `search.streaming.workers` | Background streaming consumers |
| `search.streaming.queue-capacity` | Bounded streaming queue size |
| `search.streaming.commit-every-events` | Streaming commit threshold |
| `search.streaming.commit-interval-seconds` | Time based streaming commit interval |

## 9. Build Verification

The current project builds with:

```bash
./gradlew build
```

Verified locally:

```text
BUILD SUCCESSFUL
Partitioned indexing completed
Search returned expected compliance documents
Shard statistics returned per shard counts
Metadata summary reported indexed documents
```

## 10. Next Repository

The next repository should build on this foundation and add:

1. Semantic chunking
2. Named entity extraction
3. Keyphrase extraction
4. PII detection
5. Dense embeddings
6. Hybrid BM25 and vector retrieval
7. Reranking
8. Retrieval augmented generation
9. Knowledge graph construction
10. Citation grounded question answering

That future system should remain separate so the traditional Lucene design remains clear, testable, and academically defensible.

## 11. GPU Acceleration Roadmap

The Lucene indexing and BM25 retrieval layer is primarily CPU and disk I/O bound. Adding GPU execution directly to the inverted index path would not improve the core Lucene algorithm in a meaningful way. GPU acceleration is most useful in the AI extension layer, where the workload contains dense matrix operations and model inference.

The recommended GPU enhanced architecture is:

```text
Document Store
        |
        v
Traditional Lucene Indexing
        |
        v
GPU Accelerated Enrichment Workers
        |
        v
OCR, embeddings, reranking, classification
        |
        v
Hybrid Retrieval and RAG
```

GPU suitable components:

| Component | Why GPU Helps |
| :-- | :-- |
| OCR for scanned PDFs | Parallel image processing and model based text recognition |
| Embedding generation | Transformer inference is matrix heavy |
| Cross encoder reranking | Query document pair scoring benefits from batched inference |
| Document classification | Model inference can be batched across many chunks |
| PII and entity extraction | Transformer based token classification can run faster in batches |

For this repository, GPU support is intentionally represented as an architectural extension rather than a hard dependency. This keeps the traditional search engine portable while making the next NLP, ML, RAG, and knowledge graph project GPU ready.
