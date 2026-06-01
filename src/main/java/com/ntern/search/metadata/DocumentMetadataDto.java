package com.ntern.search.metadata;

import java.time.Instant;

public record DocumentMetadataDto(
        String docId,
        String sourceUri,
        String contentType,
        int shardId,
        String indexStatus,
        Instant indexedAt,
        Instant lastSeenAt,
        int failureCount,
        String failureReason) {
}
