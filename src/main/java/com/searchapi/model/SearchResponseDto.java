package com.searchapi.model;

import java.util.List;

public record SearchResponseDto(
        String query,
        int totalHits,
        List<SearchHitDto> hits) {
}
