package com.ntern.search.indexing;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.ntern.search.config.SearchProperties;
import com.ntern.search.metadata.IndexMetadataRepository;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

@Service
public class PartitionedBatchIndexService {

    private final DocumentIndexService indexService;
    private final SearchProperties properties;
    private final IndexMetadataRepository metadataRepository;
    private final ExecutorService jobExecutor;
    private final Map<String, BatchJob> jobs = new ConcurrentHashMap<>();

    public PartitionedBatchIndexService(
            DocumentIndexService indexService,
            SearchProperties properties,
            IndexMetadataRepository metadataRepository) {
        this.indexService = indexService;
        this.properties = properties;
        this.metadataRepository = metadataRepository;
        this.jobExecutor = Executors.newFixedThreadPool(properties.getBatch().getMaxConcurrentJobs());
    }

    public BatchJobStatusDto submitLocalJob(Path root, Integer requestedPartitions) {
        int partitions = requestedPartitions == null
                ? properties.getBatch().getDefaultPartitions()
                : requestedPartitions;
        if (partitions < 1) {
            throw new IndexingException("partitions must be at least 1");
        }

        String jobId = UUID.randomUUID().toString();
        BatchJob job = new BatchJob(jobId, root, partitions);
        jobs.put(jobId, job);
        metadataRepository.createJob(jobId, root, partitions, job.submittedAt());
        jobExecutor.submit(() -> runJob(job));
        return job.status();
    }

    public BatchJobStatusDto getJob(String jobId) {
        BatchJob job = jobs.get(jobId);
        if (job == null) {
            throw new IndexingException("Unknown batch job: " + jobId);
        }
        return job.status();
    }

    public List<BatchJobStatusDto> listJobs() {
        return jobs.values().stream()
                .sorted(Comparator.comparing(BatchJob::submittedAt).reversed())
                .map(BatchJob::status)
                .toList();
    }

    @PreDestroy
    public void stop() {
        jobExecutor.shutdownNow();
    }

    private void runJob(BatchJob job) {
        job.start();
        metadataRepository.markJobStarted(job.jobId, job.startedAt);
        try {
            List<Path> files = indexService.discoverLocalFiles(job.root);
            List<List<Path>> partitions = partition(files, job.partitions);
            job.setPartitionTotals(partitions);
            metadataRepository.updateJobTotals(job.jobId, files.size());
            for (int partitionId = 0; partitionId < partitions.size(); partitionId++) {
                metadataRepository.updatePartitionTotal(job.jobId, partitionId, partitions.get(partitionId).size());
            }

            ExecutorService partitionExecutor = Executors.newFixedThreadPool(
                    Math.min(properties.getBatch().getThreads(), job.partitions));
            for (int partitionId = 0; partitionId < partitions.size(); partitionId++) {
                int currentPartition = partitionId;
                partitionExecutor.submit(() -> runPartition(job, currentPartition, partitions.get(currentPartition)));
            }
            partitionExecutor.shutdown();
            while (!partitionExecutor.isTerminated()) {
                Thread.sleep(500);
            }

            indexService.commitPending();
            job.complete();
            metadataRepository.completeJob(job.jobId, BatchJobState.COMPLETED, job.completedAt, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            job.fail("Batch job interrupted");
            metadataRepository.completeJob(job.jobId, BatchJobState.FAILED, job.completedAt, job.failureReason);
        } catch (Exception e) {
            job.fail(e.getMessage());
            metadataRepository.completeJob(job.jobId, BatchJobState.FAILED, job.completedAt, job.failureReason);
        }
    }

    private void runPartition(BatchJob job, int partitionId, List<Path> files) {
        for (Path file : files) {
            String docId = indexService.stableLocalId(file);
            try {
                indexService.indexLocalFile(file, false);
                int indexed = job.indexed.incrementAndGet();
                job.partitionIndexed.get(partitionId).incrementAndGet();
                metadataRepository.incrementPartitionIndexed(job.jobId, partitionId, docId);
                if (indexed % properties.getBatch().getCommitEveryDocuments() == 0) {
                    indexService.commitPending();
                }
            } catch (Exception e) {
                job.failed.incrementAndGet();
                job.partitionFailed.get(partitionId).incrementAndGet();
                metadataRepository.incrementPartitionFailed(job.jobId, partitionId, docId);
                System.err.printf("Partition %d failed indexing %s: %s%n", partitionId, file, e.getMessage());
            }
        }
    }

    private List<List<Path>> partition(List<Path> files, int partitionCount) {
        List<List<Path>> partitions = new ArrayList<>();
        for (int i = 0; i < partitionCount; i++) {
            partitions.add(new ArrayList<>());
        }
        for (Path file : files) {
            int partitionId = Math.floorMod(stableHash(file), partitionCount);
            partitions.get(partitionId).add(file);
        }
        return partitions;
    }

    private int stableHash(Path file) {
        return file.toAbsolutePath().normalize().toString().hashCode();
    }

    private static class BatchJob {
        private final String jobId;
        private final Path root;
        private final int partitions;
        private final Instant submittedAt = Instant.now();
        private final AtomicReference<BatchJobState> state = new AtomicReference<>(BatchJobState.QUEUED);
        private final AtomicInteger totalDocuments = new AtomicInteger();
        private final AtomicInteger indexed = new AtomicInteger();
        private final AtomicInteger failed = new AtomicInteger();
        private final List<AtomicInteger> partitionTotals = new ArrayList<>();
        private final List<AtomicInteger> partitionIndexed = new ArrayList<>();
        private final List<AtomicInteger> partitionFailed = new ArrayList<>();
        private volatile Instant startedAt;
        private volatile Instant completedAt;
        private volatile String failureReason;

        private BatchJob(String jobId, Path root, int partitions) {
            this.jobId = jobId;
            this.root = root;
            this.partitions = partitions;
            for (int i = 0; i < partitions; i++) {
                partitionTotals.add(new AtomicInteger());
                partitionIndexed.add(new AtomicInteger());
                partitionFailed.add(new AtomicInteger());
            }
        }

        private Instant submittedAt() {
            return submittedAt;
        }

        private void start() {
            startedAt = Instant.now();
            state.set(BatchJobState.RUNNING);
        }

        private void setPartitionTotals(List<List<Path>> partitionedFiles) {
            int total = 0;
            for (int i = 0; i < partitionedFiles.size(); i++) {
                int size = partitionedFiles.get(i).size();
                partitionTotals.get(i).set(size);
                total += size;
            }
            totalDocuments.set(total);
        }

        private void complete() {
            completedAt = Instant.now();
            state.set(BatchJobState.COMPLETED);
        }

        private void fail(String reason) {
            completedAt = Instant.now();
            failureReason = reason;
            state.set(BatchJobState.FAILED);
        }

        private BatchJobStatusDto status() {
            Instant end = completedAt == null ? Instant.now() : completedAt;
            Instant start = startedAt == null ? submittedAt : startedAt;
            long elapsedMillis = Math.max(1, Duration.between(start, end).toMillis());
            double docsPerSecond = indexed.get() * 1000.0 / elapsedMillis;

            List<PartitionStatsDto> partitionStats = new ArrayList<>();
            for (int i = 0; i < partitions; i++) {
                partitionStats.add(new PartitionStatsDto(
                        i,
                        partitionTotals.get(i).get(),
                        partitionIndexed.get(i).get(),
                        partitionFailed.get(i).get()));
            }

            return new BatchJobStatusDto(
                    jobId,
                    state.get(),
                    root.toAbsolutePath().normalize().toString(),
                    partitions,
                    totalDocuments.get(),
                    indexed.get(),
                    failed.get(),
                    elapsedMillis,
                    docsPerSecond,
                    failureReason,
                    submittedAt,
                    startedAt,
                    completedAt,
                    partitionStats);
        }
    }
}
