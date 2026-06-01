package com.searchapi.model;

public record ShardStatsDto(
        int shardId,
        int maxDoc,
        int liveDocs,
        int deletedDocs,
        int leafSegments) {
}
