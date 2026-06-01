package com.ntern.search.indexing;

import java.time.Instant;
import java.util.List;

public record BatchJobStatusDto(
        String jobId,
        BatchJobState state,
        String rootPath,
        int partitions,
        int totalDocuments,
        int indexed,
        int failed,
        long elapsedMillis,
        double documentsPerSecond,
        String failureReason,
        Instant submittedAt,
        Instant startedAt,
        Instant completedAt,
        List<PartitionStatsDto> partitionStats) {
}
