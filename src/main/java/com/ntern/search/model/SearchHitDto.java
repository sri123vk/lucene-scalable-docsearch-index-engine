package com.ntern.search.model;

public record SearchHitDto(
        String docId,
        String fileName,
        String sourceUri,
        String contentType,
        float score,
        String snippet) {
}
