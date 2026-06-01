package com.searchapi.api;

import com.searchapi.model.SearchResponseDto;
import com.searchapi.search.LuceneSearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final LuceneSearchService searchService;

    public SearchController(LuceneSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public SearchResponseDto search(
            @RequestParam String q,
            @RequestParam(defaultValue = "10") int limit) {
        return searchService.search(q, limit);
    }
}
