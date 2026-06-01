package com.ntern.search.api;

import java.util.List;

import com.ntern.search.metadata.DocumentMetadataDto;
import com.ntern.search.metadata.IndexMetadataRepository;
import com.ntern.search.metadata.MetadataSummaryDto;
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
