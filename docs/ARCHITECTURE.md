# Architecture

## Goal

Build the system in two layers:

1. Traditional Lucene search over S3-scale documents.
2. AI-native retrieval with NLP enrichment, embeddings, hybrid search, reranking, and RAG.

## Phase 1: Traditional Search

```text
Local Folder / S3
        |
        v
Batch Scanner
        |
        v
Multithreaded Index Workers
        |
        +--> Apache Tika extraction
        +--> Metadata normalization
        +--> Lucene document mapping
        |
        v
Apache Lucene BM25 Index
        |
        v
Spring Boot Search API
```

The first implementation indexes local folders. S3 is the next storage adapter; the indexing and search services stay the same.

## Core Phase 1 Concepts

- Inverted index using Apache Lucene.
- BM25 ranking.
- Multithreaded extraction and indexing.
- Stable document IDs.
- Incremental update through `IndexWriter.updateDocument`.
- Delete support through `IndexWriter.deleteDocuments`.
- Batch commits instead of per-document commits.
- Search API separated from ingestion.

## Phase 2: S3 and Streaming

```text
Amazon S3
   |
   +--> Batch listObjectsV2 scanner
   |
   +--> S3 Event Notification
             |
             v
          SQS/Kafka
             |
             v
       Indexing Workers
```

Required design points:

- S3 remains the source of truth.
- Queue messages are acknowledged only after successful indexing.
- Duplicate events are safe because `doc_id` is stable.
- Failed documents go to a dead-letter queue.
- Metadata table tracks `doc_id`, S3 bucket, key, version, status, shard, and failure reason.

## Phase 3: AI/NLP/RAG

```text
Document Text
     |
     v
Semantic Chunker
     |
     +--> Lucene BM25 chunk index
     +--> NLP enrichment fields
     +--> Dense vector embeddings
     +--> Entity/metadata store
     |
     v
Hybrid Retrieval
     |
     v
Reranker
     |
     v
Citation-Grounded RAG Answer
```

NLP becomes a required indexing stage:

- Language detection.
- Named entity recognition.
- Keyphrase extraction.
- PII detection.
- Document classification.
- Summarization.
- Clause/topic extraction for enterprise documents.

Hybrid retrieval combines:

- BM25 keyword retrieval.
- Dense vector semantic retrieval.
- Sparse neural retrieval if added later.
- Reranking before answer generation.

## Scale-Up Path

- Shard Lucene indexes by tenant and document hash.
- Fan out searches to relevant shards and merge top K results.
- Separate indexing workers from query-serving replicas.
- Snapshot index segments to durable storage.
- Track ingestion lag, indexing throughput, failure rate, query latency, and recall quality.
