package com.ntern.search.indexing;

public record IndexingResult(
        int indexed,
        int failed,
        long elapsedMillis) {
}
