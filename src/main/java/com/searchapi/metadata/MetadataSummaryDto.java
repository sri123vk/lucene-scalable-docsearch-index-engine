package com.searchapi.metadata;

public record MetadataSummaryDto(
        long totalDocuments,
        long indexedDocuments,
        long failedDocuments,
        long pendingDocuments) {
}
