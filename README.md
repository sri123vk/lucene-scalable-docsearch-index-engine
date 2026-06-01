# Lucene Scalable DocSearch Index Engine

A scalable Apache Lucene-based document search engine with multithreaded batch indexing, streaming updates, sharded indexes, persistent metadata, and checkpointed processing.

This project builds the traditional Lucene search foundation first. A separate project will later add NLP, ML, RAG, and knowledge graph capabilities.

## Phase 1 Features

- Apache Tika text extraction for PDFs, Office docs, HTML, text, and other common formats.
- Multithreaded batch indexing from a local folder.
- Apache Lucene BM25 inverted index.
- Document update semantics using stable `doc_id`.
- REST API for indexing and searching.

## API

Index a local folder:

```bash
curl -X POST 'http://localhost:8080/api/index/local?path=/path/to/docs'
```

Start partitioned batch indexing, which is the path designed for large backfills:

```bash
curl -X POST 'http://localhost:8080/api/index/local-partitioned?path=/path/to/docs&partitions=32'
curl 'http://localhost:8080/api/index/jobs'
```

Enqueue a streaming local-file update:

```bash
curl -X POST 'http://localhost:8080/api/index/stream/local-file?path=/path/to/doc.txt'
```

Check streaming queue status:

```bash
curl 'http://localhost:8080/api/index/stream/status'
```

Check Lucene index stats:

```bash
curl 'http://localhost:8080/api/stats/index'
```

Check persistent metadata:

```bash
curl 'http://localhost:8080/api/metadata/summary'
curl 'http://localhost:8080/api/metadata/documents?limit=10'
```

Search:

```bash
curl 'http://localhost:8080/api/search?q=contract%20renewal&limit=10'
```

## Run

Run with the included Gradle wrapper:

```bash
./gradlew bootRun
```

The service stores the Lucene index at `./data/lucene-index` by default.

Generate local compliance documents:

```bash
python3 scripts/generate_compliance_docs.py
```

Each generated compliance document contains 20 page sections and is stored under `sample-docs/compliance`.

## Next Phases

1. Add S3 batch scanner and S3 event ingestion.
2. Add SQS/Kafka update queue.
3. Add chunk-level indexing.
4. Add NLP enrichment: language detection, entities, PII, summaries, classification.
5. Add embeddings and Lucene/OpenSearch vector search.
6. Add hybrid retrieval, reranking, and citation-grounded RAG.
