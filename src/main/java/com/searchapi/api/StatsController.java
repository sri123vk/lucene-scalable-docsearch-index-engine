package com.searchapi.api;

import com.searchapi.model.IndexStatsDto;
import com.searchapi.search.IndexStatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final IndexStatsService statsService;

    public StatsController(IndexStatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/index")
    public IndexStatsDto indexStats() {
        return statsService.stats();
    }
}
