package com.ntern.search.model;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

public record SourceDocument(
        String id,
        String sourceUri,
        String fileName,
        String contentType,
        Instant lastModified,
        Path extractedTextPath,
        Map<String, String> metadata) {
}
