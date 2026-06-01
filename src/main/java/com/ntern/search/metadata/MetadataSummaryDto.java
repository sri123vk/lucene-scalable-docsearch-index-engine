package com.ntern.search.metadata;

public record MetadataSummaryDto(
        long totalDocuments,
        long indexedDocuments,
        long failedDocuments,
        long pendingDocuments) {
}
