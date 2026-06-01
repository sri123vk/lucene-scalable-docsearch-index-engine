package com.ntern.search.api;

import java.nio.file.Path;
import java.util.List;

import com.ntern.search.indexing.DocumentIndexService;
import com.ntern.search.indexing.IndexingResult;
import com.ntern.search.indexing.BatchJobStatusDto;
import com.ntern.search.indexing.PartitionedBatchIndexService;
import com.ntern.search.indexing.StreamingIndexService;
import com.ntern.search.indexing.StreamingIndexStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/index")
public class IndexController {

    private final DocumentIndexService indexService;
    private final StreamingIndexService streamingIndexService;
    private final PartitionedBatchIndexService partitionedBatchIndexService;

    public IndexController(
            DocumentIndexService indexService,
            StreamingIndexService streamingIndexService,
            PartitionedBatchIndexService partitionedBatchIndexService) {
        this.indexService = indexService;
        this.streamingIndexService = streamingIndexService;
        this.partitionedBatchIndexService = partitionedBatchIndexService;
    }

    @PostMapping("/local")
    public IndexingResult indexLocalFolder(@RequestParam String path) {
        return indexService.indexLocalFolder(Path.of(path));
    }

    @PostMapping("/local-partitioned")
    public BatchJobStatusDto indexLocalFolderPartitioned(
            @RequestParam String path,
            @RequestParam(required = false) Integer partitions) {
        return partitionedBatchIndexService.submitLocalJob(Path.of(path), partitions);
    }

    @GetMapping("/jobs")
    public List<BatchJobStatusDto> batchJobs() {
        return partitionedBatchIndexService.listJobs();
    }

    @GetMapping("/jobs/{jobId}")
    public BatchJobStatusDto batchJob(@org.springframework.web.bind.annotation.PathVariable String jobId) {
        return partitionedBatchIndexService.getJob(jobId);
    }

    @DeleteMapping("/document")
    public void deleteDocument(@RequestParam String docId) {
        indexService.deleteDocument(docId);
    }

    @PostMapping("/stream/local-file")
    public StreamingIndexStatus enqueueLocalFile(@RequestParam String path) {
        return streamingIndexService.enqueueLocalUpsert(Path.of(path));
    }

    @PostMapping("/stream/delete")
    public StreamingIndexStatus enqueueDelete(@RequestParam String docId) {
        return streamingIndexService.enqueueDelete(docId);
    }

    @GetMapping("/stream/status")
    public StreamingIndexStatus streamingStatus() {
        return streamingIndexService.status();
    }
}
