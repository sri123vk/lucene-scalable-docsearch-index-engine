package com.ntern.search.indexing;

public record StreamingIndexStatus(
        int queued,
        long processed,
        long failed,
        long pendingSinceCommit) {
}
