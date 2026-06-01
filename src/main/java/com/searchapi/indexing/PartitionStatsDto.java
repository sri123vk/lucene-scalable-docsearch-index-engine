package com.searchapi.indexing;

public record PartitionStatsDto(
        int partitionId,
        int totalDocuments,
        int indexed,
        int failed) {
}
