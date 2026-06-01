package com.ntern.search.indexing;

import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import com.ntern.search.config.SearchProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

@Service
public class StreamingIndexService {

    private final DocumentIndexService indexService;
    private final SearchProperties properties;
    private final BlockingQueue<StreamingIndexEvent> queue;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicLong processed = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();
    private final AtomicLong pendingSinceCommit = new AtomicLong();

    public StreamingIndexService(DocumentIndexService indexService, SearchProperties properties) {
        this.indexService = indexService;
        this.properties = properties;
        this.queue = new ArrayBlockingQueue<>(properties.getStreaming().getQueueCapacity());
        this.executor = Executors.newScheduledThreadPool(properties.getStreaming().getWorkers() + 1);
    }

    @PostConstruct
    public void start() {
        for (int i = 0; i < properties.getStreaming().getWorkers(); i++) {
            executor.submit(this::consume);
        }
        executor.scheduleAtFixedRate(
                this::commitIfNeeded,
                properties.getStreaming().getCommitIntervalSeconds(),
                properties.getStreaming().getCommitIntervalSeconds(),
                TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        executor.shutdownNow();
        commitIfNeeded();
    }

    public StreamingIndexStatus enqueueLocalUpsert(Path path) {
        enqueue(StreamingIndexEvent.upsertLocal(path));
        return status();
    }

    public StreamingIndexStatus enqueueDelete(String docId) {
        enqueue(StreamingIndexEvent.delete(docId));
        return status();
    }

    public StreamingIndexStatus status() {
        return new StreamingIndexStatus(
                queue.size(),
                processed.get(),
                failed.get(),
                pendingSinceCommit.get());
    }

    private void enqueue(StreamingIndexEvent event) {
        if (!queue.offer(event)) {
            throw new IndexingException("Streaming indexing queue is full");
        }
    }

    private void consume() {
        while (running.get()) {
            try {
                StreamingIndexEvent event = queue.poll(1, TimeUnit.SECONDS);
                if (event == null) {
                    continue;
                }
                process(event);
                processed.incrementAndGet();
                long pending = pendingSinceCommit.incrementAndGet();
                if (pending >= properties.getStreaming().getCommitEveryEvents()) {
                    commitIfNeeded();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                failed.incrementAndGet();
                System.err.printf("Streaming index event failed: %s%n", e.getMessage());
            }
        }
    }

    private void process(StreamingIndexEvent event) {
        switch (event.type()) {
            case UPSERT_LOCAL -> indexService.indexLocalFile(event.localPath(), false);
            case DELETE -> indexService.deleteDocument(event.docId(), false);
        }
    }

    private void commitIfNeeded() {
        if (pendingSinceCommit.getAndSet(0) > 0) {
            indexService.commitPending();
        }
    }
}
