package com.ntern.search.indexing;

import java.nio.file.Path;

public record StreamingIndexEvent(
        EventType type,
        Path localPath,
        String docId) {

    public static StreamingIndexEvent upsertLocal(Path localPath) {
        return new StreamingIndexEvent(EventType.UPSERT_LOCAL, localPath, null);
    }

    public static StreamingIndexEvent delete(String docId) {
        return new StreamingIndexEvent(EventType.DELETE, null, docId);
    }

    public enum EventType {
        UPSERT_LOCAL,
        DELETE
    }
}
