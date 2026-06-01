package com.searchapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import com.searchapi.indexing.DocumentIndexService;
import com.searchapi.metadata.IndexMetadataRepository;
import com.searchapi.model.SearchResponseDto;
import com.searchapi.search.IndexStatsService;
import com.searchapi.search.LuceneSearchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class SearchApiIntegrationTest {

    @Autowired
    private DocumentIndexService indexService;

    @Autowired
    private LuceneSearchService searchService;

    @Autowired
    private IndexStatsService statsService;

    @Autowired
    private IndexMetadataRepository metadataRepository;

    @TempDir
    private Path tempDir;

    @Test
    void indexesSearchesAndRecordsMetadata() throws Exception {
        Path documents = tempDir.resolve("documents");
        Files.createDirectories(documents);
        Files.writeString(
                documents.resolve("policy.txt"),
                "Security policy requires audit evidence, remediation workflow, and executive approval.");
        Files.writeString(
                documents.resolve("contract.txt"),
                "Vendor contract includes termination notice, renewal clause, and compliance obligations.");

        var result = indexService.indexLocalFolder(documents);
        SearchResponseDto searchResponse = searchService.search("audit evidence", 10);
        var stats = statsService.stats();
        var metadata = metadataRepository.summary();

        assertThat(result.indexed()).isEqualTo(2);
        assertThat(result.failed()).isZero();
        assertThat(searchResponse.totalHits()).isGreaterThanOrEqualTo(1);
        assertThat(searchResponse.hits().get(0).fileName()).isEqualTo("policy.txt");
        assertThat(stats.liveDocs()).isGreaterThanOrEqualTo(2);
        assertThat(metadata.indexedDocuments()).isGreaterThanOrEqualTo(2);
        assertThat(metadata.failedDocuments()).isZero();
    }
}
