package com.ntern.search.metadata;

import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import com.ntern.search.indexing.BatchJobState;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IndexMetadataRepository {

    private final JdbcTemplate jdbc;

    public IndexMetadataRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void createJob(String jobId, Path root, int partitions, Instant submittedAt) {
        jdbc.update("""
                MERGE INTO indexing_jobs KEY(job_id)
                VALUES (?, ?, ?, ?, 0, 0, 0, NULL, ?, NULL, NULL)
                """,
                jobId,
                BatchJobState.QUEUED.name(),
                root.toAbsolutePath().normalize().toString(),
                partitions,
                Timestamp.from(submittedAt));
        for (int i = 0; i < partitions; i++) {
            jdbc.update("""
                    MERGE INTO indexing_partitions KEY(job_id, partition_id)
                    VALUES (?, ?, 0, 0, 0, NULL, ?)
                    """, jobId, i, Timestamp.from(submittedAt));
        }
    }

    public void markJobStarted(String jobId, Instant startedAt) {
        jdbc.update("""
                UPDATE indexing_jobs
                SET state = ?, started_at = ?
                WHERE job_id = ?
                """, BatchJobState.RUNNING.name(), Timestamp.from(startedAt), jobId);
    }

    public void updateJobTotals(String jobId, int totalDocuments) {
        jdbc.update("UPDATE indexing_jobs SET total_documents = ? WHERE job_id = ?", totalDocuments, jobId);
    }

    public void updatePartitionTotal(String jobId, int partitionId, int totalDocuments) {
        jdbc.update("""
                UPDATE indexing_partitions
                SET total_documents = ?, updated_at = ?
                WHERE job_id = ? AND partition_id = ?
                """, totalDocuments, Timestamp.from(Instant.now()), jobId, partitionId);
    }

    public void incrementPartitionIndexed(String jobId, int partitionId, String docId) {
        jdbc.update("""
                UPDATE indexing_partitions
                SET indexed = indexed + 1, last_doc_id = ?, updated_at = ?
                WHERE job_id = ? AND partition_id = ?
                """, docId, Timestamp.from(Instant.now()), jobId, partitionId);
        jdbc.update("UPDATE indexing_jobs SET indexed = indexed + 1 WHERE job_id = ?", jobId);
    }

    public void incrementPartitionFailed(String jobId, int partitionId, String docId) {
        jdbc.update("""
                UPDATE indexing_partitions
                SET failed = failed + 1, last_doc_id = ?, updated_at = ?
                WHERE job_id = ? AND partition_id = ?
                """, docId, Timestamp.from(Instant.now()), jobId, partitionId);
        jdbc.update("UPDATE indexing_jobs SET failed = failed + 1 WHERE job_id = ?", jobId);
    }

    public void completeJob(String jobId, BatchJobState state, Instant completedAt, String failureReason) {
        jdbc.update("""
                UPDATE indexing_jobs
                SET state = ?, completed_at = ?, failure_reason = ?
                WHERE job_id = ?
                """, state.name(), Timestamp.from(completedAt), failureReason, jobId);
    }

    public void recordDocumentSeen(String docId, String sourceUri, String contentType, int shardId) {
        jdbc.update("""
                MERGE INTO document_index_metadata KEY(doc_id)
                VALUES (?, ?, ?, ?, ?, NULL, ?, 0, NULL)
                """,
                docId,
                sourceUri,
                contentType,
                shardId,
                "PENDING",
                Timestamp.from(Instant.now()));
    }

    public void recordDocumentIndexed(String docId, String sourceUri, String contentType, int shardId) {
        jdbc.update("""
                MERGE INTO document_index_metadata KEY(doc_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, 0, NULL)
                """,
                docId,
                sourceUri,
                contentType,
                shardId,
                "INDEXED",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now()));
    }

    public void recordDocumentFailed(String docId, String sourceUri, String contentType, int shardId, String reason) {
        jdbc.update("""
                MERGE INTO document_index_metadata KEY(doc_id)
                VALUES (
                    ?, ?, ?, ?, ?, NULL, ?,
                    COALESCE((SELECT failure_count FROM document_index_metadata WHERE doc_id = ?), 0) + 1,
                    ?
                )
                """,
                docId,
                sourceUri,
                contentType,
                shardId,
                "FAILED",
                Timestamp.from(Instant.now()),
                docId,
                truncate(reason));
    }

    public MetadataSummaryDto summary() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM document_index_metadata", Long.class);
        Long indexed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM document_index_metadata WHERE index_status = 'INDEXED'", Long.class);
        Long failed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM document_index_metadata WHERE index_status = 'FAILED'", Long.class);
        Long pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM document_index_metadata WHERE index_status = 'PENDING'", Long.class);
        return new MetadataSummaryDto(nullToZero(total), nullToZero(indexed), nullToZero(failed), nullToZero(pending));
    }

    public List<DocumentMetadataDto> recentDocuments(int limit) {
        return jdbc.query("""
                SELECT doc_id, source_uri, content_type, shard_id, index_status,
                       indexed_at, last_seen_at, failure_count, failure_reason
                FROM document_index_metadata
                ORDER BY last_seen_at DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new DocumentMetadataDto(
                        rs.getString("doc_id"),
                        rs.getString("source_uri"),
                        rs.getString("content_type"),
                        rs.getInt("shard_id"),
                        rs.getString("index_status"),
                        toInstant(rs.getTimestamp("indexed_at")),
                        toInstant(rs.getTimestamp("last_seen_at")),
                        rs.getInt("failure_count"),
                        rs.getString("failure_reason")),
                Math.max(1, Math.min(limit, 500)));
    }

    private Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private long nullToZero(Long value) {
        return value == null ? 0 : value;
    }

    private String truncate(String value) {
        if (value == null || value.length() <= 4096) {
            return value;
        }
        return value.substring(0, 4096);
    }
}
