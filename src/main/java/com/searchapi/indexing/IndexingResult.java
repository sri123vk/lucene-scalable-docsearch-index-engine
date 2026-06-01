package com.searchapi.indexing;

public record IndexingResult(
        int indexed,
        int failed,
        long elapsedMillis) {
}
