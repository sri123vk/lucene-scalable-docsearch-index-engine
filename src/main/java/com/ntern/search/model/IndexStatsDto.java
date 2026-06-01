package com.ntern.search.model;

import java.util.List;

public record IndexStatsDto(
        int maxDoc,
        int liveDocs,
        int deletedDocs,
        int leafSegments,
        int shardCount,
        List<ShardStatsDto> shards) {
}
