package com.searchapi.api;

import java.util.List;

import com.searchapi.metadata.DocumentMetadataDto;
import com.searchapi.metadata.IndexMetadataRepository;
import com.searchapi.metadata.MetadataSummaryDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/metadata")
public class MetadataController {

    private final IndexMetadataRepository metadataRepository;

    public MetadataController(IndexMetadataRepository metadataRepository) {
        this.metadataRepository = metadataRepository;
    }

    @GetMapping("/summary")
    public MetadataSummaryDto summary() {
        return metadataRepository.summary();
    }

    @GetMapping("/documents")
    public List<DocumentMetadataDto> recentDocuments(@RequestParam(defaultValue = "50") int limit) {
        return metadataRepository.recentDocuments(limit);
    }
}
